// SPDX-License-Identifier: GPL-3.0-only
package io.legado.app.inkaura

import com.script.ScriptBindings
import com.script.rhino.RhinoScriptEngine
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class PixivSourceTest {
    private val source = JSONObject(File("src/main/assets/pixiv.json").readText())
    private val shared = RhinoScriptEngine.getRuntimeScope(ScriptBindings()).also {
        RhinoScriptEngine.eval(source.getString("jsLib"), it)
    }
    private val host = Host()
    private fun eval(js: String): Any? {
        val scope = ScriptBindings().apply {
            prototype = shared
            for (key in listOf("java", "cookie", "cache", "source", "result")) put(key, host)
        }
        return RhinoScriptEngine.eval(js, scope, null)
    }

    @Suppress("UNUSED_PARAMETER")
    class Host {
        var cookies = "other=x; PHPSESSID=12345_test; lang=zh"
        var home = """token\":\"aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa\""""
        val values = mutableMapOf<String, String>()
        val removed = mutableListOf<String>()
        val bookSourceComment = "Pixiv\n\n测试"
        val lastUpdateTime = 0L
        fun get(key: String) = values[key]
        @JvmOverloads fun put(key: String, value: Any, ttl: Int = 0) { values[key] = value.toString() }
        fun delete(key: String) { values.remove(key) }
        fun getCookie(url: String, key: String?) = cookies
        fun removeCookie(url: String) { removed.add(url) }
        fun md5Encode(input: String) = io.legado.app.utils.MD5Utils.md5Encode(input)
        fun getWebViewUA() = "Test WebView"
        fun getUserAgent() = "Test"
        var browserCalls = 0
        fun startBrowserAwait(url: String, title: String, refetch: Boolean) = apply { browserCalls++ }
        var status = 200
        fun code() = status
        fun ajax(url: String) = when {
            url == "https://www.pixiv.net/" -> home
            url.contains("/ajax/search/novels/") -> """{"body":{"novel":{"data":[]}}}"""
            else -> """{"body":{"total":0}}"""
        }
        fun s2t(text: String) = text
        fun t2s(text: String) = text
        fun timeFormat(time: Long) = "test"
        fun log(text: String) { assertFalse(text.contains("aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa")) }
        fun longToast(text: String) { fail(text) }
    }

    @Test fun firstLoginAndFirstRequestHaveCompleteState() {
        assertEquals(true, eval(source.getString("loginUrl") + "\nlogin()"))
        assertEquals("12345", host.get("pixivUid"))
        assertEquals(host.cookies, host.get("pixivCookie"))
        assertEquals(true, eval("isLogin()"))
        eval(source.getString("loginCheckJs"))
        assertEquals(host.cookies, JSONObject(host.get("pixivHeaders")!!).getString("Cookie"))
    }

    @Test fun searchConsumesTheCheckedResponseWithoutReopeningLogin() {
        assertEquals(true, eval("loginPixiv()"))
        host.values.putAll(mapOf("inputAuthor" to "", "inputTags" to ""))
        val urlRule = source.getString("searchUrl").removePrefix("@js:")
        val url = eval("var key = 'test', page = 1;\n$urlRule").toString()
        assertTrue(url.contains("/ajax/search/novels/test"))
        eval(source.getString("loginCheckJs"))
        val search = source.getJSONObject("ruleSearch").getString("bookList").removePrefix("@js:")
        val response = JSONObject.quote(host.ajax(url))
        val novels = eval("result = $response;\n$search") as List<*>
        assertTrue(novels.isEmpty())
        assertEquals(1, host.browserCalls)
        assertTrue(host.removed.isEmpty())
    }

    @Test fun legacyUidAndExpiredCopyRecoverFromLiveCookie() {
        assertEquals(true, eval("loginPixiv()"))
        host.delete("pixivSessionTag")
        host.delete("pixivUid")
        eval(source.getString("loginCheckJs"))
        assertEquals("12345", host.get("pixivUid"))
        host.delete("pixivCookie")
        assertEquals(true, eval("isLogin()"))
        assertEquals(host.cookies, host.get("pixivCookie"))
    }

    @Test fun unfinishedBrowserAndMissingTokenFailClosed() {
        for (bad in listOf("", "PHPSESSID=invalid", "otherPHPSESSID=123_fake")) {
            host.cookies = bad
            assertEquals(false, eval("loginPixiv()"))
        }
        host.cookies = "PHPSESSID=12345_test"
        host.home = "<html>Login</html>"
        assertEquals(false, eval("loginPixiv()"))
        assertEquals(false, eval("isLogin()"))
    }

    @Test fun changedOrMissingSessionCannotReuseToken() {
        assertEquals(true, eval("loginPixiv()"))
        for (bad in listOf("", "PHPSESSID=12345_other", "PHPSESSID=54321_test")) {
            host.cookies = bad
            assertEquals(false, eval("isLogin()"))
        }
        host.cookies = "PHPSESSID=12345_other"
        host.delete("pixivCookie")
        assertEquals(false, eval("isLogin()"))
        eval(source.getString("loginCheckJs"))
        assertTrue(host.removed.isEmpty())
    }

    @Test fun transientFailurePreservesLoginButUnauthorizedRequiresLogin() {
        assertEquals(true, eval("loginPixiv()"))
        host.status = 503
        assertSame(host, eval(source.getString("loginCheckJs")))
        assertEquals(true, eval("isLogin()"))
        host.status = 401
        assertSame(host, eval(source.getString("loginCheckJs")))
        assertEquals(false, eval("isLogin()"))
        assertTrue(host.removed.isEmpty())
    }

    @Test fun logoutClearsOnlyPixiv() {
        assertEquals(true, eval("loginPixiv()"))
        eval(source.getString("loginCheckJs"))
        eval(source.getString("loginUrl") + "\nremoveCookie()")
        assertEquals(listOf("https://www.pixiv.net", "https://accounts.pixiv.net"), host.removed)
        assertEquals(false, eval("isLogin()"))
        for (key in listOf("pixivCsrfToken", "pixivCookie", "pixivUid", "pixivHeaders", "pixivSessionTag")) assertNull(host.get(key))
    }
}
