# SPDX-License-Identifier: GPL-3.0-only
"""Apply the app overlay to a generated checkout of the pinned Sigma revision."""

from pathlib import Path
import os
import shutil
import subprocess
import sys
import xml.etree.ElementTree as ET

root = Path(__file__).resolve().parent
upstream = Path(sys.argv[1]).resolve()
app = upstream / "app"
kotlin = "app/src/main/java/io/legado/app"

def upstream_text(path):
    return subprocess.check_output(
        ["git", "-C", str(upstream), "show", f"HEAD:{path}"], encoding="utf-8"
    )

def update(path, replacements):
    contents = upstream_text(path)
    for old, new in replacements:
        if old not in contents:
            raise ValueError(f"Missing expected upstream text in {path}: {old}")
        contents = contents.replace(old, new)
    (upstream / path).write_text(contents, encoding="utf-8")

update("app/build.gradle", [
    ("    alias libs.plugins.google.services\n",
     "    id 'org.jetbrains.kotlin.plugin.compose'\n"),
    ("def gitCommits = Integer.parseInt('git rev-list HEAD --count'.execute().text.trim())\n", ""),
    ('applicationId "io.legado.app"', 'applicationId "io.legado.reader"'),
    ("        minSdk 21\n", "        minSdk 23\n"),
    ("            applicationIdSuffix '.release'\n", ""),
    ("        versionCode 10000 + gitCommits", "        versionCode 10046"),
    ("        versionName version", '        versionName "0.4.4"'),
    ("    buildFeatures {\n        buildConfig = true\n        viewBinding = true\n    }\n",
     "    buildFeatures {\n        buildConfig = true\n        viewBinding = true\n        compose = true\n    }\n"),
    ("    implementation(libs.media3.exoplayer)\n", "    implementation(libs.media3.exoplayer)\n"
     "    implementation(libs.media3.session)\n"
     "    implementation 'androidx.javascriptengine:javascriptengine:1.0.0'\n"
     "    implementation 'org.jetbrains.kotlinx:kotlinx-coroutines-guava:1.10.2'\n"
     "    implementation platform('androidx.compose:compose-bom:2026.02.01')\n"
     "    implementation 'androidx.compose.ui:ui'\n"
     "    implementation 'androidx.compose.ui:ui-graphics'\n"
     "    implementation 'androidx.compose.ui:ui-tooling-preview'\n"
     "    implementation 'androidx.compose.foundation:foundation'\n"
     "    implementation 'androidx.compose.material3:material3'\n"
     "    implementation 'androidx.compose.material:material-icons-extended'\n"
     "    implementation 'androidx.compose.animation:animation'\n"
     "    implementation(libs.activity.compose)\n"
     "    implementation 'androidx.lifecycle:lifecycle-runtime-compose:2.9.4'\n"
     "    implementation 'io.github.kyant0:backdrop:1.0.6'\n"),
    ("    testImplementation(libs.junit)\n", "    testImplementation(libs.junit)\n"
     "    testImplementation 'com.vaadin.external.google:android-json:0.0.20131108.vaadin1'\n"),
    ("    implementation platform(libs.firebase.bom)\n", ""),
    ("    implementation libs.firebase.analytics\n", ""),
    ("    implementation libs.firebase.perf\n", ""),
])
update("build.gradle", [
    ("    alias libs.plugins.google.services apply false\n",
     "    id 'org.jetbrains.kotlin.plugin.compose' version '2.3.0' apply false\n"),
])
if sys.platform == "win32":
    # KSP cannot relativize Glide's dependency classes across Windows drives.
    gradle_home = Path(os.environ.get("GRADLE_USER_HOME") or Path.home() / ".gradle")
    # Running tests and R8 in the same daemon exhausted Sigma's 512 MiB limit.
    properties = upstream_text("gradle.properties").replace(
        "-XX:MaxMetaspaceSize=512m", "-XX:MaxMetaspaceSize=1g"
    )
    if gradle_home.resolve().drive.lower() != upstream.drive.lower():
        properties += "\nksp.incremental=false\n"
    (upstream / "gradle.properties").write_bytes(properties.encode("utf-8"))

proguard_text = upstream_text("app/proguard-rules.pro") + """
# Kyant0 Liquid Glass Backdrop & Shapes
-keep class com.kyant.backdrop.** { *; }
-keep class com.kyant.shapes.** { *; }
-dontwarn com.kyant.backdrop.**
-dontwarn com.kyant.shapes.**
"""
(upstream / "app/proguard-rules.pro").write_text(proguard_text, encoding="utf-8")

# Require normal certificate validation in both rule requests and login WebViews.
update(f"{kotlin}/help/http/HttpHelper.kt", [
    ("        .sslSocketFactory(SSLHelper.unsafeSSLSocketFactory, SSLHelper.unsafeTrustManager)\n", ""),
    ("        .hostnameVerifier(SSLHelper.unsafeHostnameVerifier)\n", ""),
])
update(f"{kotlin}/help/JsExtensions.kt", [
    ("import io.legado.app.help.http.SSLHelper\n", ""),
    ("                .sslSocketFactory(SSLHelper.unsafeSSLSocketFactory)\n", ""),
])
for path in (
    "help/http/BackstageWebView.kt", "ui/login/WebViewLoginFragment.kt",
    "ui/browser/WebViewActivity.kt", "ui/widget/dialog/BottomWebViewDialog.kt",
    "ui/rss/read/ReadRssActivity.kt",
):
    replacements = [("handler?.proceed()", "handler?.cancel()")]
    if path in ("ui/browser/WebViewActivity.kt", "ui/rss/read/ReadRssActivity.kt"):
        replacements.append(("            currentWebView.pauseTimers()\n", ""))
    if path == "ui/browser/WebViewActivity.kt":
        # Wait for explicit confirmation after the account redirect. Intermediate
        # pages can otherwise replace the main site's cookie with a different one.
        replacements.extend([
            ("AppCookieManager.applyToWebView(url)", "if (!viewModel.isPixivLogin) AppCookieManager.applyToWebView(url)"),
            ("super.onPageFinished(view, url)", "super.onPageFinished(view, url)\n"
             "            if (viewModel.isPixivLogin) return"),
        ])
    update(f"{kotlin}/{path}", replacements)

update(f"{kotlin}/ui/browser/WebViewModel.kt", [
    ("    var sourceVerificationEnable: Boolean = false", """    var sourceVerificationEnable: Boolean = false
    val isPixivLogin: Boolean get() = sourceVerificationEnable &&
        sourceOrigin == io.legado.app.inkaura.pixivSourceKey &&
        baseUrl.substringBefore('?') == "https://accounts.pixiv.net/login" """.rstrip()),
    ('        if (refetchAfterSuccess) {', '''        if (isPixivLogin) {
            val home = "https://www.pixiv.net/"
            val cookies = android.webkit.CookieManager.getInstance().getCookie(home)
            execute {
                io.legado.app.help.CacheManager.deleteMemory("pixiv.net_session_cookie")
                io.legado.app.help.http.CookieStore.setCookie(home, cookies.orEmpty())
                SourceVerificationHelp.setResult(sourceOrigin, "confirmed", home)
            }.onSuccess { success.invoke() }
            return
        }
        if (refetchAfterSuccess) {'''),
])

# WebView.pauseTimers() affects the entire process, including the reader UI.
# Keep the per-instance onPause() calls for pooled login browsers.
update(f"{kotlin}/help/webView/WebViewPool.kt", [
    ("                        webview.pauseTimers()\n", ""),
])

for filename in ("ReaderProvider.kt", "ShortCuts.kt"):
    (upstream / kotlin / "api" / filename).unlink(missing_ok=True)

manifest_path = "app/src/main/AndroidManifest.xml"
ET.register_namespace("android", "http://schemas.android.com/apk/res/android")
ET.register_namespace("tools", "http://schemas.android.com/tools")
android = "{http://schemas.android.com/apk/res/android}"
manifest = ET.fromstring(upstream_text(manifest_path))
ET.SubElement(manifest, "uses-sdk", {"{http://schemas.android.com/tools}overrideLibrary": "androidx.javascriptengine"})
application = manifest.find("application")
application.set(android + "allowBackup", "false")
application.set(android + "icon", "@mipmap/legado_launcher")
ET.SubElement(application, "meta-data", {
    android + "name": "firebase_analytics_collection_enabled",
    android + "value": "false",
})
for component in list(application):
    component_name = component.get(android + "name")
    if component_name == ".api.ReaderProvider":
        application.remove(component)
        continue
    if component_name == ".ui.association.FileAssociationActivity":
        component.set(android + "exported", "false")
        for intent_filter in list(component.findall("intent-filter")):
            component.remove(intent_filter)
    for intent_filter in list(component.findall("intent-filter")):
        if component_name == ".receiver.SharedReceiverActivity" and any(
            action.get(android + "name") == "android.intent.action.SEND"
            for action in intent_filter.findall("action")
        ):
            component.remove(intent_filter)
            continue
        if any(category.get(android + "name") == "android.intent.category.LAUNCHER"
               for category in intent_filter.findall("category")):
            component.remove(intent_filter)
activity = ET.SubElement(application, "activity", {
    android + "name": ".inkaura.InkAuraActivity",
    android + "exported": "true",
    android + "launchMode": "singleTask",
    android + "windowSoftInputMode": "adjustResize",
    android + "configChanges": "orientation|screenSize|smallestScreenSize|screenLayout|keyboardHidden|uiMode",
})
launcher = ET.SubElement(activity, "intent-filter")
ET.SubElement(launcher, "action", {android + "name": "android.intent.action.MAIN"})
ET.SubElement(launcher, "category", {android + "name": "android.intent.category.LAUNCHER"})

view_mime_filter = ET.SubElement(activity, "intent-filter")
ET.SubElement(view_mime_filter, "action", {android + "name": "android.intent.action.VIEW"})
ET.SubElement(view_mime_filter, "category", {android + "name": "android.intent.category.DEFAULT"})
ET.SubElement(view_mime_filter, "category", {android + "name": "android.intent.category.BROWSABLE"})
for scheme in ("content", "file"):
    ET.SubElement(view_mime_filter, "data", {android + "scheme": scheme})
book_mimes = ("text/plain", "text/txt", "application/epub+zip", "application/epub", "application/octet-stream")
for mime in book_mimes:
    ET.SubElement(view_mime_filter, "data", {android + "mimeType": mime})

book_path_patterns = (
    ("pathAdvancedPattern", r".*\.[tT][xX][tT]"),
    ("pathPattern", r".*\.txt"),
    ("pathPattern", r".*\.TXT"),
    ("pathAdvancedPattern", r".*\.[eE][pP][uU][bB]"),
    ("pathPattern", r".*\.epub"),
    ("pathPattern", r".*\.EPUB"),
)

for include_wildcard_mime in (True, False):
    view_ext_filter = ET.SubElement(activity, "intent-filter")
    ET.SubElement(view_ext_filter, "action", {android + "name": "android.intent.action.VIEW"})
    ET.SubElement(view_ext_filter, "category", {android + "name": "android.intent.category.DEFAULT"})
    ET.SubElement(view_ext_filter, "category", {android + "name": "android.intent.category.BROWSABLE"})
    ET.SubElement(view_ext_filter, "data", {android + "host": "*"})
    for scheme in ("content", "file"):
        ET.SubElement(view_ext_filter, "data", {android + "scheme": scheme})
    if include_wildcard_mime:
        ET.SubElement(view_ext_filter, "data", {android + "mimeType": "*/*"})
    for attr_name, pattern in book_path_patterns:
        ET.SubElement(view_ext_filter, "data", {android + attr_name: pattern})

send_filter = ET.SubElement(activity, "intent-filter")
ET.SubElement(send_filter, "action", {android + "name": "android.intent.action.SEND"})
ET.SubElement(send_filter, "action", {android + "name": "android.intent.action.SEND_MULTIPLE"})
ET.SubElement(send_filter, "category", {android + "name": "android.intent.category.DEFAULT"})
for mime in book_mimes:
    ET.SubElement(send_filter, "data", {android + "mimeType": mime})
ET.SubElement(application, "service", {
    android + "name": ".inkaura.ModelWorkService",
    android + "exported": "false",
    android + "foregroundServiceType": "dataSync",
    android + "stopWithTask": "true",
})
playback = ET.SubElement(application, "service", {
    android + "name": ".inkaura.ChapterPlaybackService",
    android + "exported": "true",
    android + "foregroundServiceType": "mediaPlayback",
})
ET.SubElement(ET.SubElement(playback, "intent-filter"), "action", {
    android + "name": "androidx.media3.session.MediaSessionService",
})
ET.SubElement(application, "service", {
    android + "name": ".inkaura.ChapterSynthesisService",
    android + "exported": "false",
    android + "foregroundServiceType": "dataSync",
})
ET.ElementTree(manifest).write(upstream / manifest_path, encoding="utf-8", xml_declaration=True)

overlay = app / "src/main/java/io/legado/app/inkaura"
if overlay.exists():
    shutil.rmtree(overlay)
shutil.copytree(root / "src/main/kotlin/io/legado/app/inkaura", overlay)
shutil.copytree(root / "src/test/kotlin", app / "src/test/java", dirs_exist_ok=True)
shutil.copytree(root / "src/main/res", app / "src/main/res", dirs_exist_ok=True)
assets = app / "src/main/assets"
for dirname in ("inkaura-web", "inkaura-migrate", "examples"):
    directory = assets / dirname
    if directory.is_dir():
        shutil.rmtree(directory)
for filename in ("source-samples.json", "fishVoices.json", "defaultData/bookSources.json"):
    (assets / filename).unlink(missing_ok=True)
shutil.copytree(root / "src/main/assets", assets, dirs_exist_ok=True)
subprocess.run([sys.executable, root / "pixiv/sync.py", "--output", assets / "pixiv.json"], check=True)
shutil.copyfile(root / "build/synthesis/synthesis.js", assets / "inkaura-synthesis.js")
shutil.copyfile(upstream / "LICENSE", app / "src/main/assets/sigma-license.txt")
