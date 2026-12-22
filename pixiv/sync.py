"""Build the bundled Legado novel source. Only --sync reads another checkout."""
import argparse
import json
from pathlib import Path
import subprocess

ROOT = Path(__file__).resolve().parent
UPSTREAM = ROOT / "upstream.json"
KEY = "https://www.pixiv.net/novel"


def replace_section(text, start, end, replacement=""):
    if text.count(start) != 1 or text.count(end) != 1:
        raise ValueError(f"Review PixivSource changes around {start!r} and {end!r}")
    first = text.index(start)
    last = text.index(end, first + len(start))
    return text[:first] + replacement + text[last:]


def adapt(snapshot):
    source = snapshot["source"].copy()
    if source["bookSourceUrl"] != KEY or source["bookSourceType"] != 0 or not source["enabledCookieJar"]:
        raise ValueError("Expected the Sigma Pixiv novel source with CookieJar enabled")
    source["bookSourceComment"] += "\nLegado / PixivSource " + snapshot["revision"]
    source["jsLib"] = replace_section(
        source["jsLib"], "function isLogin() {", "function checkLogin() {",
        (ROOT / "session.js").read_text(encoding="utf-8") + "\n",
    )
    # The Compose app has its own account controls. Keep search, catalog and content rules.
    source["loginUrl"] = "function login() { return loginPixiv() }\nfunction removeCookie() { clearPixivSession() }"
    source.pop("loginUi")
    source["customButton"] = False
    check = source["loginCheckJs"]
    check = replace_section(check, "    u.checkPixiv = ", "    u.debugFunc = ")
    check = replace_section(check, "    u.login = ", "    // 将多个长篇小说解析为一本书")
    check = replace_section(check, "; u.checkPixiv()", "\n    util = u;")
    check = replace_section(check, "function getPixivUid()", "function getHeaders()")
    # Return the original response. A second request would mask the status we just checked.
    tail = "java.getStrResponse(null, null)"
    check = replace_section(check, "\npublicFunc()\n", tail, """
publicFunc()
if (result.code() === 401) {
    cache.delete("pixivCsrfToken")
    cache.delete("pixivHeaders")
} else if (result.code() === 200 && isLogin()) {
    getWebViewUA()
    getHeaders()
    if (!util.settings.FAST) checkMessageThread()
}
""")
    source["loginCheckJs"] = check.replace(tail, "result")
    # Only the explicit account action may open the browser or clear a session.
    for key in ("ruleSearch", "ruleExplore"):
        rule = source[key] = source[key].copy()
        lines = rule["bookList"].splitlines(keepends=True)
        calls = [i for i, line in enumerate(lines) if line.strip() == "util.removeCookie(); util.login()"]
        if len(calls) != 1 or not all(lines[calls[0] + n].strip().startswith("sleepToast(") for n in (-1, 1)):
            raise ValueError(f"Review {key} login flow")
        i = calls[0]
        del lines[i - 1:i + 2]
        rule["bookList"] = "".join(lines)
    return source


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--sync", type=Path, help="local checkout of DowneyRem/PixivSource")
    parser.add_argument("--output", type=Path, help="write the adapted JSON here")
    args = parser.parse_args()
    if args.sync:
        def git(*params):
            return subprocess.check_output(["git", "-C", args.sync, *params], encoding="utf-8")
        revision = git("rev-parse", "HEAD").strip()
        sources = json.loads(git("show", revision + ":pixiv.json"))
        source, = (item for item in sources if item["bookSourceUrl"] == KEY)
        snapshot = {"repository": "https://github.com/DowneyRem/PixivSource", "revision": revision, "source": source}
    else:
        snapshot = json.loads(UPSTREAM.read_text(encoding="utf-8"))
    adapted = adapt(snapshot)
    if args.sync:
        UPSTREAM.write_bytes((json.dumps(snapshot, ensure_ascii=False, indent=2) + "\n").encode("utf-8"))
    if args.output:
        args.output.write_bytes((json.dumps(adapted, ensure_ascii=False, indent=2) + "\n").encode("utf-8"))
    print("PixivSource", snapshot["revision"], adapted["bookSourceComment"].splitlines()[2])


if __name__ == "__main__":
    main()
