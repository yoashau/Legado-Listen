// SPDX-License-Identifier: GPL-3.0-only
package io.legado.app.inkaura.data

import android.content.Context
import io.legado.app.inkaura.model.VoiceAlternative
import org.json.JSONObject

internal class VoiceCatalog(context: Context) {
    private val data by lazy {
        context.assets.open("voiceCatalog.json").bufferedReader().use { JSONObject(it.readText()) }
    }

    val fish by lazy { readVoices("fish-audio") }
    val google by lazy { readVoices("google") }
    val voices by lazy { fish + google }

    private val genderByVoice by lazy {
        voices.associate { (it.provider to (it.remoteId ?: it.id).lowercase()) to it.gender }
    }

    fun withCatalogGender(voice: VoiceAlternative): VoiceAlternative {
        if (!voice.gender.isNullOrBlank()) return voice
        val key = voice.provider to (voice.remoteId ?: voice.id).lowercase()
        val gender = genderByVoice[key] ?: return voice
        return voice.copy(gender = gender)
    }

    fun narratorId(model: String): String =
        data.getJSONObject("narrators").optString(model.substringBefore('/'), "Charon")

    fun speechTestVoice(model: String): String {
        val provider = model.substringBefore('/')
        val id = narratorId(model)
        val voice = voices.firstOrNull { it.provider == provider && it.id == id }
        return voice?.remoteId ?: voice?.id ?: "Kore"
    }

    private fun readVoices(provider: String): List<VoiceAlternative> {
        val entries = data.getJSONArray(provider)
        return List(entries.length()) { index ->
            JsonCodec.decodeVoice(entries.getJSONObject(index)).copy(provider = provider)
        }
    }
}
