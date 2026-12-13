# Legado Android（阅读）

Android 界面使用 Kotlin 和 Jetpack Compose。APK 内含原生界面、内置音色清单和后台合成脚本。

书源解析、JavaScript 登录和章节缓存沿用阅读 Sigma 3.26.021623。Android 的 AI 设置使用手机本地保存的 OpenRouter 密钥。书源和 AI 请求从手机直接发出。

## 构建

使用 Node.js 22 或更新版本、JDK 17 和 Android SDK 36。在项目根目录运行。

```sh
npm ci --prefix android/synthesis
./android/build.sh
```

脚本先构建后台合成脚本，再应用 Android 源码和资源覆盖层，构建并签名锁定版本的 Sigma 工程。发布新版本时，在 `prepare.py` 中更新 `versionName` 并递增 `versionCode`。脚本会输出 `android/dist/Legado-<versionName>.apk`。正式应用包名是 `io.legado.reader`。

发布签名文件默认放在 `~/.config/legado/android-signing/`，也可以通过 `LEGADO_SIGNING_DIR` 指定目录。目录里保存 `release.p12` 和 `password`，密钥别名为 `legado-reader`。后续版本使用同一套签名文件才能覆盖升级。

用 `./android/build.sh --prepare` 可以只准备工程，再用 Android Studio 打开 `android/build/sigma`。

## 试用

- 进入「发现 → 书源」，可以从网址、粘贴 JSON 或本地文件导入 Legado 小说规则。
- 全新安装的书架为空。导入 TXT、EPUB 或书架备份时，系统会打开文件选择器。
- APK 内置基于 [PixivSource](https://github.com/DowneyRem/PixivSource) 的小说书源，随应用升级。移除后可在书源管理中导入上述仓库地址恢复。登录后等 Pixiv 主页加载完成，点右上角的勾确认。上游版本和同步步骤见 [AGENTS.md](../AGENTS.md#更新-android-内置的-pixiv-小说书源)。

Android 代码按 GPL-3.0 提供，生成的 APK 包含 Sigma 许可文本。[固定版本源码](https://github.com/Luoyacheng/legado-E/tree/4cfe9f7fd2f64507a80357c672c165cfee8d4c3c)
