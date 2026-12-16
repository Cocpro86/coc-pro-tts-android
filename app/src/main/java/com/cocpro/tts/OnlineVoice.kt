package com.cocpro.tts

import android.content.Context
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import java.util.UUID

internal class OnlineVoice(context: Context) {
    private val prefs = context.getSharedPreferences("online-voice", Context.MODE_PRIVATE)
    val origin get() = prefs.getString("origin", "").orEmpty()
    val token get() = prefs.getString("token", "").orEmpty()
    val voiceId get() = prefs.getString("voice", "").orEmpty()
    val voiceLabel get() = prefs.getString("label", "Giọng cá nhân").orEmpty()
    val ready get() = voiceId.isNotEmpty() && origin.isNotEmpty() && token.length >= 32

    fun configure(origin: String, token: String) {
        val url = URL(origin.trim().trimEnd('/'))
        require(url.protocol == "https" && url.host.isNotBlank() && url.userInfo == null &&
            url.path.isEmpty() && url.query == null && url.ref == null) { "Nhập địa chỉ HTTPS gốc của VPS." }
        require(token.length >= 32 && token.length <= 256 && token.none { it.isWhitespace() }) { "Mã truy cập không hợp lệ." }
        require((!ready && prefs.getString("pending", "").orEmpty().isEmpty()) || (url.toString() == this.origin && token == this.token)) {
            "Xóa giọng trên máy chủ cũ trước khi đổi kết nối."
        }
        check(prefs.edit().putString("origin", url.toString()).putString("token", token).commit())
    }

    private fun request(path: String, method: String, body: ByteArray? = null,
                        type: String? = null, consent: Boolean = false): ByteArray {
        require(origin.isNotEmpty() && token.length >= 32) { "Chưa cấu hình máy chủ AI." }
        val c = URL(origin + path).openConnection() as HttpsURLConnection
        try {
            c.instanceFollowRedirects = false
            c.connectTimeout = 15_000
            c.readTimeout = 180_000
            c.requestMethod = method
            c.setRequestProperty("Authorization", "Bearer " + token)
            if (consent) c.setRequestProperty("X-Voice-Consent", "yes")
            if (body != null) {
                c.doOutput = true
                c.setRequestProperty("Content-Type", requireNotNull(type))
                c.setFixedLengthStreamingMode(body.size)
                c.outputStream.use { it.write(body) }
            }
            val code = c.responseCode
            check(code in 200..299) { "Máy chủ AI trả lỗi HTTP " + code }
            return c.inputStream.use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    check(out.size() + n <= 5_760_000) { "Âm thanh vượt giới hạn" }
                    out.write(buf, 0, n)
                }
                out.toByteArray()
            }
        } finally { c.disconnect() }
    }

    fun health() {
        val response = JSONObject(String(request("/health", "GET"), Charsets.UTF_8))
        check(response.getString("model") == "v3nano" && response.getInt("api") == 1)
    }

    fun create(clip: File, label: String): ByteArray {
        require(clip.length() in 144044..400000)
        val id = voiceId.ifEmpty { UUID.randomUUID().toString() }
        // Persist a pending ID for retries and cleanup; do not advertise before success.
        val pending = prefs.getString("pending", id) ?: id
        check(prefs.edit().putString("pending", pending).commit())
        val pcm = request("/voices/" + pending, "PUT", clip.readBytes(), "audio/wav", true)
        validate(pcm)
        check(prefs.edit().putString("voice", pending).putString("label", label.take(80)).remove("pending").commit())
        return pcm
    }

    fun synthesize(text: String, speed: Float = 1f): ByteArray {
        require(ready && text.isNotBlank() && text.length <= 300)
        return request("/voices/" + voiceId + "/synthesize", "POST",
            JSONObject().put("text", text).put("speed", speed.coerceIn(0.5f, 2f).toDouble()).toString().toByteArray(Charsets.UTF_8), "application/json").also { validate(it) }
    }

    fun delete() {
        val ids = listOf(voiceId, prefs.getString("pending", "").orEmpty()).filter { it.isNotEmpty() }.distinct()
        for (id in ids) request("/voices/" + id, "DELETE")
        check(prefs.edit().remove("voice").remove("label").remove("pending").commit())
    }

    companion object {
        fun validate(pcm: ByteArray) {
            require(pcm.isNotEmpty() && pcm.size % 2 == 0 && pcm.size <= 5_760_000)
        }
        fun floats(pcm: ByteArray): FloatArray {
            validate(pcm)
            val b = java.nio.ByteBuffer.wrap(pcm).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            return FloatArray(pcm.size / 2) { b.short / 32768f }
        }
        fun savePreview(file: File, pcm: ByteArray) {
            validate(pcm)
            file.outputStream().use { out ->
                fun ascii(s: String) { out.write(s.toByteArray(Charsets.US_ASCII)) }
                fun le(n: Int, size: Int) { repeat(size) { out.write(n ushr (it * 8) and 255) } }
                ascii("RIFF"); le(36 + pcm.size, 4); ascii("WAVEfmt "); le(16, 4)
                le(1, 2); le(1, 2); le(24000, 4); le(48000, 4); le(2, 2); le(16, 2)
                ascii("data"); le(pcm.size, 4); out.write(pcm)
            }
        }
    }
}
