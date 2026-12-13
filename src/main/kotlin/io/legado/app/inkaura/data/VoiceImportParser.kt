// SPDX-License-Identifier: GPL-3.0-only
package io.legado.app.inkaura.data

import io.legado.app.inkaura.model.VoiceAlternative
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.net.URLDecoder

internal data class VoiceImportResult(
    val voices: List<VoiceAlternative>,
    val skipped: Int,
)

internal object VoiceImportParser {
    private val HEX_32 = Regex("^[a-fA-F0-9]{32}$")
    private val VALID_ID = Regex("^[a-zA-Z0-9][a-zA-Z0-9._:-]{0,127}$")
    private val VALID_GENDERS = setOf("男声", "女声", "中性")
    private val LEADING_ENGINE_PREFIX = Regex(
        "^(?:fish\\s*audio|fish\\s*speech|fish|http\\s*tts|gemini|tts)\\s*[-_·:：/|\\s]+",
        RegexOption.IGNORE_CASE,
    )
    private val BEARER_STRIP_REGEX = Regex("""(?i)\bbearer\s+[A-Za-z0-9._\-+/=]+""")
    private val AUTH_STRIP_REGEX = Regex(
        """(?i)\\?["']?(?:authorization|api[_-]?key|secret|token|x-api-key|cookie)\\?["']?\s*[:=]\s*(?:\\?["'][^"'}\\]*\\?["']|[^"',}\s&\\]+)""",
    )
    private val EXPLICIT_FISH_HEX_REGEX = Regex(
        """(?i)["']?(?:reference_id|referenceId|model_id|modelId|toneID|toneId|voice_id|voiceId|speaker_id|speakerId)["']?\s*[:=]\s*\\?["']?([a-f0-9]{32})""",
    )
    private val FALLBACK_HEX_32_REGEX = Regex("""(?<![a-fA-F0-9])([a-fA-F0-9]{32})(?![a-fA-F0-9])""")
    private val VOICE_FIELD_REGEX = Regex(
        """(?i)["']?(?:voice|voice_id|voiceId|voiceName|speaker)["']?\s*[:=]\s*\\?["']?([a-zA-Z0-9_-]{2,48})""",
    )
    private val UNQUOTED_TEMPLATE_REGEX = Regex("""(?<!["'])\{\{[^{}]*\}\}(?!["'])""")
    private val SPLIT_CONFIG_REGEX = Regex(""",\s*(?=\{)""")
    private val WORK_SEPARATORS = listOf("·", "—", "：", ":", "-")
    private const val MAX_VOICES = 5000

    fun parse(
        raw: String,
        knownGoogleIds: Set<String>,
    ): VoiceImportResult {
        val clean = raw.removePrefix("\uFEFF").trim()
        if (clean.isBlank()) {
            throw IllegalArgumentException("请选择有效的音色包或 Legado HttpTTS JSON")
        }

        val root = runCatching { JSONTokener(clean).nextValue() }.getOrElse {
            throw IllegalArgumentException("无法解析 JSON，请检查音色文件或内容格式")
        }

        val googleByLower = knownGoogleIds.associateBy { it.lowercase() }

        var skipped = 0
        val extracted = mutableListOf<VoiceAlternative>()

        when {
            root is JSONObject && root.optJSONArray("voices") != null -> {
                val topProvider = root.optString("provider").trim().takeIf { it.isNotBlank() }
                val arr = root.getJSONArray("voices")
                val limit = minOf(arr.length(), MAX_VOICES)
                skipped += (arr.length() - limit).coerceAtLeast(0)
                for (i in 0 until limit) {
                    val item = arr.optJSONObject(i)
                    if (item == null) {
                        skipped++
                        continue
                    }
                    val parsed = parsePackItem(item, topProvider, googleByLower)
                    if (parsed != null) extracted.add(parsed) else skipped++
                }
            }

            (root is JSONObject && root.has("url") && !root.has("voices")) ||
                (root is JSONArray && arrayLooksLikeHttpTts(root)) -> {
                val items = when (root) {
                    is JSONObject -> listOf(root)
                    is JSONArray -> (0 until root.length()).mapNotNull { root.optJSONObject(it) }
                    else -> emptyList()
                }
                val limit = minOf(items.size, MAX_VOICES)
                skipped += (items.size - limit).coerceAtLeast(0)
                for (i in 0 until limit) {
                    val parsed = parseHttpTtsItem(items[i], googleByLower)
                    if (parsed != null) extracted.add(parsed) else skipped++
                }
            }

            root is JSONArray -> {
                val limit = minOf(root.length(), MAX_VOICES)
                skipped += (root.length() - limit).coerceAtLeast(0)
                for (i in 0 until limit) {
                    val item = root.optJSONObject(i)
                    if (item == null) {
                        skipped++
                        continue
                    }
                    val parsed = parsePackItem(item, null, googleByLower)
                    if (parsed != null) extracted.add(parsed) else skipped++
                }
            }

            root is JSONObject && looksLikeSingleVoice(root) -> {
                val parsed = parsePackItem(root, null, googleByLower)
                if (parsed != null) extracted.add(parsed) else skipped++
            }

            else -> throw IllegalArgumentException("请选择有效的音色包或 Legado HttpTTS JSON")
        }

        val deduped = deduplicate(extracted)
        if (deduped.isEmpty()) {
            if (skipped > 0) {
                throw IllegalArgumentException("未识别到兼容音色（已跳过 $skipped 条不兼容的 HttpTTS 规则）")
            }
            throw IllegalArgumentException("请选择有效的音色包或 Legado HttpTTS JSON")
        }

        return VoiceImportResult(
            voices = deduped,
            skipped = skipped,
        )
    }

    private fun arrayLooksLikeHttpTts(arr: JSONArray): Boolean {
        val sampleCount = minOf(arr.length(), 10)
        for (i in 0 until sampleCount) {
            if (arr.optJSONObject(i)?.has("url") == true) return true
        }
        return false
    }

    private fun looksLikeSingleVoice(obj: JSONObject): Boolean =
        obj.optString("name").isNotBlank() && (
            obj.has("remoteId") ||
                obj.has("toneID") ||
                obj.has("toneId") ||
                obj.has("reference_id") ||
                obj.has("referenceId") ||
                obj.has("id")
            )

    private fun parsePackItem(
        item: JSONObject,
        defaultProvider: String?,
        googleByLower: Map<String, String>,
    ): VoiceAlternative? {
        val name = item.optString("name").trim()
        if (name.isBlank() || name.length > 120) return null

        val remoteId = firstNonBlank(
            item.optString("remoteId"),
            item.optString("toneID"),
            item.optString("toneId"),
            item.optString("reference_id"),
            item.optString("referenceId"),
        )?.lowercase()

        val rawId = item.optString("id").trim()

        val provider = firstNonBlank(
            item.optString("provider"),
            defaultProvider,
        )?.lowercase() ?: when {
            remoteId != null && HEX_32.matches(remoteId) -> "fish-audio"
            rawId.lowercase() in googleByLower -> "google"
            !remoteId.isNullOrBlank() -> "fish-audio"
            else -> null
        } ?: return null

        val finalId: String
        val finalRemoteId: String?
        when (provider) {
            "fish-audio" -> {
                if (remoteId == null || !HEX_32.matches(remoteId)) return null
                finalRemoteId = remoteId
                finalId = if (VALID_ID.matches(rawId)) rawId else "fish_$remoteId"
            }

            "openai" -> return null

            "google" -> {
                val canonical = googleByLower[rawId.lowercase()]
                    ?: remoteId?.let { googleByLower[it.lowercase()] }
                    ?: rawId
                if (!VALID_ID.matches(canonical)) return null
                finalId = canonical
                finalRemoteId = null
            }

            else -> {
                if (!VALID_ID.matches(rawId)) return null
                finalId = rawId
                finalRemoteId = remoteId
            }
        }

        val work = firstNonBlank(item.optString("work"), item.optString("group"))?.take(120)
        val aliases = item.optJSONArray("aliases")?.let { arr ->
            buildList {
                for (i in 0 until minOf(arr.length(), 32)) {
                    val alias = arr.optString(i).trim()
                    if (alias.isNotBlank() && alias.length <= 120) add(alias)
                }
            }
        }.orEmpty()
        val gender = item.optString("gender").trim().takeIf { it in VALID_GENDERS }
        val styleSummary = firstNonBlank(item.optString("styleSummary"), item.optString("style")).orEmpty().take(120)
        val genericSafe = item.optBoolean("genericSafe", false)

        return VoiceAlternative(
            id = finalId,
            name = name,
            styleSummary = styleSummary,
            provider = provider,
            gender = gender,
            remoteId = finalRemoteId,
            work = work,
            aliases = aliases,
            genericSafe = genericSafe,
        )
    }

    private fun parseHttpTtsItem(
        item: JSONObject,
        googleByLower: Map<String, String>,
    ): VoiceAlternative? {
        val rawUrl = item.optString("url").trim()
        if (rawUrl.isBlank()) return null

        val splitMatch = SPLIT_CONFIG_REGEX.find(rawUrl)
        val baseUrl = if (splitMatch != null) rawUrl.substring(0, splitMatch.range.first).trim() else rawUrl
        val configText = if (splitMatch != null) rawUrl.substring(splitMatch.range.last + 1).trim() else ""
        val rawName = item.optString("name").trim()

        val configJson = parseRelaxedJsonObject(configText)
        val bodyRaw = configJson?.optString("body")?.takeIf { it.isNotBlank() } ?: ""
        val bodyJson = parseRelaxedJsonObject(bodyRaw)
        val queryParams = parseQueryParams(baseUrl)

        val sanitizedSearchText = listOf(bodyRaw, configText, baseUrl)
            .joinToString(" ") { stripAuthSecrets(it) }

        val fishHexKeys = listOf(
            "reference_id", "referenceId", "model_id", "modelId",
            "toneID", "toneId", "voice_id", "voiceId", "speaker_id", "speakerId",
        )

        var fishHex = fishHexKeys.firstNotNullOfOrNull { key ->
            bodyJson?.optString(key)?.trim()?.takeIf { HEX_32.matches(it) }
                ?: configJson?.optString(key)?.trim()?.takeIf { HEX_32.matches(it) }
                ?: queryParams[key]?.trim()?.takeIf { HEX_32.matches(it) }
        }
        if (fishHex == null) {
            val genericVoice = firstNonBlank(
                bodyJson?.optString("voice"),
                configJson?.optString("voice"),
                queryParams["voice"],
            )
            if (genericVoice != null && HEX_32.matches(genericVoice)) {
                fishHex = genericVoice
            }
        }
        if (fishHex == null) {
            fishHex = EXPLICIT_FISH_HEX_REGEX.find(sanitizedSearchText)?.groupValues?.getOrNull(1)
        }
        if (fishHex == null && mentionsFish(baseUrl, rawName)) {
            fishHex = FALLBACK_HEX_32_REGEX.find(sanitizedSearchText)?.groupValues?.getOrNull(1)
        }

        val provider: String
        val voiceId: String
        val remoteId: String?

        if (fishHex != null) {
            val hex = fishHex.lowercase()
            provider = "fish-audio"
            voiceId = "fish_$hex"
            remoteId = hex
        } else {
            val candidateVoice = firstNonBlank(
                bodyJson?.optString("voice"),
                bodyJson?.optString("voiceName"),
                bodyJson?.optString("voice_id"),
                bodyJson?.optString("voiceId"),
                configJson?.optString("voice"),
                configJson?.optString("voiceName"),
                queryParams["voice"],
                queryParams["voiceName"],
                VOICE_FIELD_REGEX.find(sanitizedSearchText)?.groupValues?.getOrNull(1),
            ) ?: return null

            provider = "google"
            voiceId = googleByLower[candidateVoice.lowercase()] ?: return null
            remoteId = null
        }

        val (work, displayName) = parseWorkAndName(rawName, voiceId)
        return VoiceAlternative(
            id = voiceId,
            name = displayName,
            styleSummary = "从 HttpTTS 导入",
            provider = provider,
            remoteId = remoteId,
            work = work,
        )
    }

    private fun stripAuthSecrets(text: String): String =
        AUTH_STRIP_REGEX.replace(BEARER_STRIP_REGEX.replace(text, " "), " ")

    private fun mentionsFish(baseUrl: String, name: String): Boolean {
        val combined = "$baseUrl $name".lowercase()
        return "fish.audio" in combined ||
            "fish-audio" in combined ||
            "fishaudio" in combined ||
            "fishspeech" in combined ||
            "fish speech" in combined
    }

    private fun parseRelaxedJsonObject(raw: String): JSONObject? {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("{")) return null
        runCatching { return JSONObject(trimmed) }
        val sanitized = UNQUOTED_TEMPLATE_REGEX.replace(trimmed, "\"\"")
        return runCatching { JSONObject(sanitized) }.getOrNull()
    }

    private fun parseQueryParams(url: String): Map<String, String> {
        val queryIndex = url.indexOf('?')
        if (queryIndex < 0 || queryIndex == url.lastIndex) return emptyMap()
        val query = url.substring(queryIndex + 1).substringBefore('#')
        val out = LinkedHashMap<String, String>()
        for (pair in query.split('&')) {
            val eq = pair.indexOf('=')
            if (eq <= 0) continue
            val key = decodeUrlComponent(pair.substring(0, eq)).trim()
            val value = decodeUrlComponent(pair.substring(eq + 1)).trim()
            if (key.isNotBlank() && value.isNotBlank()) {
                out[key] = value
            }
        }
        return out
    }

    private fun decodeUrlComponent(value: String): String =
        runCatching { URLDecoder.decode(value, "UTF-8") }.getOrDefault(value)

    private fun parseWorkAndName(rawName: String, fallbackId: String): Pair<String?, String> {
        var cleaned = rawName.trim()
        repeat(3) {
            val next = LEADING_ENGINE_PREFIX.replaceFirst(cleaned, "").trim()
            if (next == cleaned) return@repeat
            cleaned = next
        }
        if (cleaned.isBlank()) {
            cleaned = rawName.trim().ifBlank { fallbackId }
        }
        for (sep in WORK_SEPARATORS) {
            val idx = cleaned.indexOf(sep)
            if (idx > 0 && idx < cleaned.lastIndex) {
                val left = cleaned.substring(0, idx).trim()
                val right = cleaned.substring(idx + sep.length).trim()
                if (left.length in 1..20 && right.length in 1..24 && !right.contains(sep)) {
                    return left to right
                }
            }
        }
        return null to cleaned.take(120)
    }

    private fun deduplicate(voices: List<VoiceAlternative>): List<VoiceAlternative> {
        val ordered = LinkedHashMap<String, VoiceAlternative>(voices.size)
        for (voice in voices) {
            val key = "${voice.provider.orEmpty()}:${voice.id}"
            ordered[key] = voice
        }
        return ordered.values.toList()
    }

    private fun firstNonBlank(vararg values: String?): String? =
        values.firstOrNull { !it.isNullOrBlank() }?.trim()
}
