// Shared by the app's account badge, search, and Sigma's loginCheckJs.
// Rhino gives shared-library functions the current rule's bindings via this.
function pixivSessionId(cookies) {
    const match = String(cookies || "").match(/(?:^|;\s*)PHPSESSID=(([1-9]\d*)_[^;\s]+)/)
    return match && {session: match[1], uid: match[2]}
}

function isLogin() {
    const {java, cache} = this
    const cookies = String(java.getCookie("https://www.pixiv.net/", null) || "")
    const live = this.pixivSessionId(cookies)
    const token = cache.get("pixivCsrfToken")
    if (!live || !token) return false

    const uid = cache.get("pixivUid")
    const previous = cache.get("pixivCookie")
    const cached = this.pixivSessionId(previous)
    // Compare the session even after the short-lived copy expires.
    const tag = cache.get("pixivSessionTag")
    if (tag && String(tag) !== String(java.md5Encode(live.session))) return false
    // A legacy installation can be missing either UID or the one-hour cookie copy.
    // Never associate a token with an unknown or changed session.
    if (uid && String(uid) !== live.uid) return false
    if (cached ? cached.session !== live.session : !uid) return false
    if (!tag) cache.put("pixivSessionTag", java.md5Encode(live.session))
    if (!uid) cache.put("pixivUid", live.uid)
    if (String(previous) !== cookies) cache.put("pixivCookie", cookies, 3600)
    return true
}

function loginPixiv() {
    const {java, cache} = this
    const options = {headers: {"User-Agent": this.getWebViewUA()}}
    java.startBrowserAwait("https://accounts.pixiv.net/login," + JSON.stringify(options), "登录账号", false)
    // startBrowserAwait returns a synthetic HTTP 200 even for an unfinished login.
    const home = "https://www.pixiv.net/"
    const before = this.pixivSessionId(java.getCookie(home, null))
    if (!before) return false
    const html = String(java.ajax(home) || "")
    const token = html.match(/token\\":\\"([a-z0-9]{32})/)
    const cookies = String(java.getCookie(home, null) || "")
    const after = this.pixivSessionId(cookies)
    if (!token || !after || before.session !== after.session) return false

    cache.delete("pixivHeaders")
    cache.put("pixivSessionTag", java.md5Encode(after.session))
    cache.put("pixivUid", after.uid)
    cache.put("pixivCookie", cookies, 3600)
    cache.put("pixivCsrfToken", token[1])
    return true
}

function clearPixivSession() {
    const {cookie, cache} = this
    cookie.removeCookie("https://www.pixiv.net")
    cookie.removeCookie("https://accounts.pixiv.net")
    for (let key of ["pixivUid", "pixivCookie", "pixivCsrfToken", "pixivHeaders", "PixivHeaders", "pixivSessionTag"]) {
        cache.delete(key)
    }
}
