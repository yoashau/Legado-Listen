// SPDX-License-Identifier: GPL-3.0-only
package io.legado.app.inkaura

import android.content.Context
import io.legado.app.inkaura.data.VoiceCatalog
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.io.InterruptedIOException
import java.net.SocketTimeoutException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.roundToInt

internal class OpenRouterService(context: Context, private val voiceCatalog: VoiceCatalog) {
    private val prefs = context.getSharedPreferences("inkaura_ai", Context.MODE_PRIVATE)
    private val client = OkHttpClient.Builder()
        .followRedirects(false)
        .callTimeout(3, TimeUnit.MINUTES)
        .readTimeout(2, TimeUnit.MINUTES)
        .build()
    private val speechClient = client.newBuilder()
        .callTimeout(4, TimeUnit.MINUTES)
        .readTimeout(3, TimeUnit.MINUTES)
        .build()
    private val defaults = JSONObject(asset(context, "modelDefaults.json"))

    suspend fun request(route: String, body: JSONObject): Any = when (route) {
        "settings/GET" -> settings()
        "settings/PUT" -> {
            val key = body.optString("key").trim()
            require(validKey(key)) { "请输入以 sk-or-v1- 开头的 OpenRouter API 密钥" }
            prefs.edit().putString("key", key).apply()
            settings()
        }
        "settings/DELETE" -> {
            prefs.edit().remove("key").apply()
            settings()
        }
        "settings/models/PUT" -> {
            val chat = model(body.optString("chatModel"))
            val speech = speechModel(body.optString("speechModel"))
            // Validate the whole form before publishing any change. An omitted key stays saved.
            val candidate = body.optString("key").trim()
            require(candidate.isEmpty() || validKey(candidate)) { "请输入有效的 OpenRouter API 密钥" }
            val edit = prefs.edit().putString("chatModel", chat).putString("speechModel", speech)
            if (candidate.isNotEmpty()) edit.putString("key", candidate)
            edit.apply()
            settings()
        }
        "settings/models/DELETE" -> {
            prefs.edit().remove("chatModel").remove("speechModel").apply()
            settings()
        }
        "settings/test/POST" -> {
            val candidate = body.optString("key").trim()
            require(candidate.isEmpty() || validKey(candidate)) { "请输入有效的 OpenRouter API 密钥" }
            val key = candidate.ifEmpty(::savedKey)
            when (body.optString("service")) {
                "chat" -> chat(key, modelFor(body, "chatModel"), JSONObject().put("system", "Reply in one short sentence.").put("input", "你好"))
                "speech" -> {
                    val model = modelFor(body, "speechModel")
                    val voice = voiceCatalog.speechTestVoice(model)
                    speech(key, model, JSONObject().put("input", "你好，这是一段语音连接测试。").put("voice", voice))
                }
                else -> throw ReaderServiceException("请选择测试项目")
            }
        }
        "chat/POST" -> chat(savedKey(), modelFor(body, "chatModel"), body)
        "speech/POST" -> speech(savedKey(), modelFor(body, "speechModel"), body)
        else -> throw ReaderServiceException("找不到此接口")
    }

    private fun savedKey() = prefs.getString("key", null).orEmpty()

    private fun setting(name: String): String = prefs.getString(name, null) ?: defaults.getString(name)

    private fun settings() = JSONObject()
        .put("source", if (savedKey().isBlank()) "none" else "saved")
        .put("chatModel", setting("chatModel"))
        .put("speechModel", setting("speechModel"))

    private fun modelFor(body: JSONObject, name: String): String {
        val value = body.optString("model").ifBlank { body.optString(name) }.ifBlank { setting(name) }
        return if (name == "speechModel") speechModel(value) else model(value)
    }

    private fun speechModel(value: String) = model(value).also {
        require(!it.startsWith("openai/", ignoreCase = true)) { "请选择已在 OpenRouter 上架的语音模型" }
    }

    private fun model(value: String): String = value.trim().also {
        require(it.isNotEmpty()) { "请输入模型 ID" }
    }

    private suspend fun chat(key: String, model: String, body: JSONObject): JSONObject {
        val system = body.opt("system") as? String ?: ""
        val input = body.opt("input") as? String ?: ""
        require(system.length <= 4500 && input.isNotBlank() && input.length <= 45000) { "无效的文本模型请求" }
        val json = body.optBoolean("json")
        val messages = JSONArray(listOf(
            JSONObject().put("role", "system").put("content", system),
            JSONObject().put("role", "user").put("content", input),
        ))
        val request = JSONObject().put("model", model)
            .put("messages", messages)
            .put("max_tokens", if (json) 2400 else 1400)
        if (json) {
            request.put("response_format", JSONObject().put("type", "json_object"))
        }
        return remote(key, "chat/completions", request) { response ->
            val data = JSONObject(response.body.readLimited(2_000_000).toString(Charsets.UTF_8))
            val message = data.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")
            val content = message?.opt("content") as? String
            require(!content.isNullOrBlank()) { "文本模型没有返回内容" }
            JSONObject().put("content", content).put("model", data.optString("model", model))
        }
    }

    private suspend fun speech(key: String, model: String, body: JSONObject): ByteArray {
        val input = body.opt("input") as? String ?: ""
        val voice = body.opt("voice") as? String ?: ""
        require(input.isNotBlank() && input.length <= 1200 && voiceId.matches(voice)) { "无效的语音或朗读文本" }
        val request = JSONObject().put("model", model).put("input", input).put("response_format", "pcm")
        if (voice.isNotBlank()) request.put("voice", voice)
        return remote(key, "audio/speech", request, speechClient) { response ->
            val type = response.header("Content-Type").orEmpty()
            val bytes = response.body.readLimited(16_000_000)
            val rate = sampleRate.find(type)?.groupValues?.get(1)?.toIntOrNull()
                ?: if (model.startsWith("fish-audio/")) 44100 else 24000
            require(type.startsWith("audio/pcm") && bytes.isNotEmpty() && bytes.size % 2 == 0 &&
                rate in 8000..96000 &&
                !invalidChannels.containsMatchIn(type)) { "语音服务返回了无法播放的音频" }
            if (rate == 24000) bytes else resample(bytes, rate)
        }
    }

    private fun resample(bytes: ByteArray, rate: Int): ByteArray {
        val input = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        val size = (input.limit() * 24000.0 / rate).roundToInt().coerceAtLeast(1)
        val output = ByteBuffer.allocate(size * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (index in 0 until size) {
            val offset = (index * rate.toDouble() / 24000).coerceAtMost(input.limit() - 1.0)
            val left = offset.toInt()
            val first = input[left].toInt()
            val second = input[(left + 1).coerceAtMost(input.limit() - 1)].toInt()
            output.putShort((first + (second - first) * (offset - left)).roundToInt().toShort())
        }
        return output.array()
    }

    private suspend fun <T> remote(
        key: String, path: String, payload: JSONObject, transport: OkHttpClient = client, read: (Response) -> T,
    ): T {
        val speech = path == "audio/speech"
        require(key.isNotBlank()) { "请先在「模型设置」中添加密钥" }
        val request = Request.Builder().url("https://openrouter.ai/api/v1/$path")
            .header("Authorization", "Bearer $key")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()
        return suspendCancellableCoroutine { continuation ->
            val call = transport.newCall(request)
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, error: IOException) {
                    continuation.resumeWithException(transportError(error, speech))
                }

                override fun onResponse(call: Call, response: Response) {
                    val result = runCatching {
                        response.use {
                            if (!it.isSuccessful) throw responseError(it)
                            read(it)
                        }
                    }.recoverCatching { error ->
                        throw if (error is IOException) transportError(error, speech, receiving = true) else error
                    }
                    continuation.resumeWith(result)
                }
            })
        }
    }

    private fun responseError(response: Response): ReaderServiceException {
        val error = runCatching {
            JSONObject(response.body.readLimited(100_000).toString(Charsets.UTF_8)).optJSONObject("error")
        }.getOrNull()
        val detail = error?.optString("message")?.takeIf { it.isNotBlank() }
            ?.replace(secret, "[已隐藏]")?.take(250) ?: "请求失败"
        val metadata = error?.optJSONObject("metadata")
        val headers = metadata?.optJSONObject("headers")
        fun header(name: String): String? = response.header(name)
            ?: headers?.let { values ->
                values.keys().asSequence().firstOrNull { it.equals(name, ignoreCase = true) }
                    ?.let { values.optString(it).takeIf { value -> value.isNotBlank() } }
            }
        return ReaderServiceException(
            "OpenRouter ${response.code} · $detail", "openrouter-http-${response.code}", header("Retry-After"),
            header("X-RateLimit-Reset"), metadata?.optString("limit_source")?.takeIf { it.isNotBlank() },
        )
    }

    private fun transportError(error: IOException, speech: Boolean, receiving: Boolean = false): ReaderServiceException {
        val timeout = error is SocketTimeoutException || error is InterruptedIOException
        val message = when {
            timeout && receiving && speech -> "接收语音片段超时"
            timeout && speech -> "等待 OpenRouter 语音响应超时"
            timeout -> "等待 OpenRouter 模型响应超时"
            receiving && speech -> "语音片段传输中断"
            else -> "无法连接 OpenRouter，请检查网络"
        }
        val code = when {
            error is javax.net.ssl.SSLException -> "openrouter-tls"
            timeout -> "openrouter-timeout"
            else -> "openrouter-network"
        }
        return ReaderServiceException(message, code)
    }

    private companion object {
        val voiceId = Regex("[A-Za-z0-9][A-Za-z0-9._:-]{0,127}")
        val secret = Regex("sk-[\\w-]+")
        const val fishSpeechModel = "fish-audio/s3-pro:free"
        val sampleRate = Regex("\\brate=(\\d+)", RegexOption.IGNORE_CASE)
        val invalidChannels = Regex("channels=(?!1(?:\\D|$))")

        fun validKey(key: String) = Regex("sk-or-v1-[A-Za-z0-9_-]{24,180}").matches(key)
        fun asset(context: Context, name: String) = context.assets.open(name).bufferedReader().use { it.readText() }
    }
}

internal suspend fun Call.awaitResponse() = suspendCancellableCoroutine { continuation ->
    continuation.invokeOnCancellation { cancel() }
    enqueue(object : Callback {
        override fun onFailure(call: Call, e: IOException) {
            continuation.resumeWithException(e)
        }

        override fun onResponse(call: Call, response: Response) {
            continuation.resume(response) { _, undelivered, _ -> undelivered.close() }
        }
    })
}
