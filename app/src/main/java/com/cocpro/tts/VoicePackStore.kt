package com.cocpro.tts

import android.content.Context
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.security.MessageDigest

/** Local storage for individual model assets. No network or synthesis dependency. */
class VoicePackStore(context: Context) {
    private val root = File(context.filesDir, "voice-packs")
    private fun checkedName(value: String): String {
        require(value.matches(Regex("[A-Za-z0-9][A-Za-z0-9_.-]{0,127}")))
        return value
    }

    fun asset(pack: String, name: String): File =
        File(File(root, checkedName(pack)), checkedName(name))

    /** Replaces an asset only after its expected digest and size are verified. */
    @Synchronized
    fun installAsset(pack: String, name: String, source: InputStream,
                     expectedSha256: String, expectedBytes: Long): File {
        require(expectedSha256.matches(Regex("[a-fA-F0-9]{64}")))
        require(expectedBytes in 1..2_147_483_648L)
        val target = asset(pack, name)
        val dir = requireNotNull(target.parentFile)
        check(dir.isDirectory || dir.mkdirs())
        val temporary = File.createTempFile(".incoming-", ".part", dir)
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            var count = 0L
            FileOutputStream(temporary).use { output ->
                val buffer = ByteArray(65536)
                while (true) {
                    val n = source.read(buffer)
                    if (n < 0) break
                    if (n == 0) continue
                    count += n
                    require(count <= expectedBytes) { "Asset exceeds expected size" }
                    digest.update(buffer, 0, n)
                    output.write(buffer, 0, n)
                }
                output.fd.sync()
            }
            require(count == expectedBytes) { "Asset size mismatch" }
            val actual = digest.digest().joinToString("") { "%02x".format(it.toInt() and 255) }
            require(actual.equals(expectedSha256, ignoreCase = true)) { "Asset checksum mismatch" }
            android.system.Os.rename(temporary.absolutePath, target.absolutePath)
            return target
        } finally {
            temporary.delete()
        }
    }
}
