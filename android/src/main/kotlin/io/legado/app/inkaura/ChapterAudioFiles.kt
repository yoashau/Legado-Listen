// SPDX-License-Identifier: GPL-3.0-only
package io.legado.app.inkaura

import android.content.Context
import android.util.AtomicFile
import android.util.Base64
import org.json.JSONObject
import java.io.File
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest

internal class ChapterAudioFiles(context: Context) {
    private val directory = File(context.filesDir, "inkaura-audio").apply { mkdirs() }

    fun file(key: String): File {
        require(key.length in 1..150 && key.matches(Regex("[a-zA-Z0-9:_-]+"))) { "无效的音频标识" }
        return File(directory, key)
    }

    fun read(key: String): ByteArray? = try {
        AtomicFile(file(key)).readFully()
    } catch (_: java.io.FileNotFoundException) {
        null
    }

    fun write(key: String, data: ByteArray) = write(file(key)) { it.write(data) }

    fun wave(key: String, pcmKeys: List<String>): File {
        val destination = file(key)
        if (destination.isFile) return destination
        val clips = pcmKeys.map(::file)
        require(clips.isNotEmpty() && clips.all { it.isFile }) { "找不到章节音频片段" }
        val length = clips.sumOf { it.length() }
        require(length in 1..Int.MAX_VALUE - 44L) { "章节音频过大" }
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray()).putInt(length.toInt() + 36)
        header.put("WAVEfmt ".toByteArray()).putInt(16).putShort(1).putShort(1)
        header.putInt(24_000).putInt(48_000).putShort(2).putShort(16)
        header.put("data".toByteArray()).putInt(length.toInt())
        write(destination) { output ->
            output.write(header.array())
            clips.forEach { clip -> clip.inputStream().use { it.copyTo(output) } }
        }
        return destination
    }

    fun playbackFile(key: String?, pcmKeys: List<String>): File? {
        key?.let { file(it).takeIf(File::isFile)?.let { saved -> return saved } }
        if (pcmKeys.isEmpty()) return null
        val last = pcmKeys.last()
        val derived = "playback:" + digest(pcmKeys.joinToString("\n"))
        if (!file(last).isFile) return null
        return wave(derived, pcmKeys)
    }

    fun prunePlaybackFiles(keep: Set<String>) {
        directory.listFiles { file -> file.name.startsWith("playback:") && file.name !in keep }
            ?.forEach { it.delete() }
    }

    fun clear() {
        directory.listFiles()?.forEach { it.delete() }
    }

    fun upload(body: JSONObject) {
        val destination = file(body.getString("key"))
        val uploadId = body.getString("uploadId")
        require(uploadId.matches(Regex("[a-zA-Z0-9-]{1,64}")))
        val partial = File(directory, "upload-$uploadId")
        val offset = body.getLong("offset")
        val data = Base64.decode(body.getString("bytes"), Base64.NO_WRAP)
        require(data.size <= chunkSize && offset in 0..Int.MAX_VALUE.toLong())
        if (offset == 0L) partial.writeBytes(data) else {
            check(partial.length() == offset) { "音频传输中断" }
            partial.appendBytes(data)
        }
        if (body.optBoolean("last")) check(partial.renameTo(destination)) { "无法保存音频" }
    }

    private fun write(target: File, store: (OutputStream) -> Unit) {
        val atomic = AtomicFile(target)
        val output = atomic.startWrite()
        try {
            store(output)
            atomic.finishWrite(output)
        } catch (error: Throwable) {
            atomic.failWrite(output)
            throw error
        }
    }

    companion object {
        private const val chunkSize = 384 * 1024
        fun digest(text: String): String = MessageDigest.getInstance("SHA-256")
            .digest(text.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }
}
