package com.cocpro.tts

import java.io.File
import java.security.MessageDigest

/** A manifest must originate from an independently approved model release, not the imported pack. */
internal object VerifiedVoicePack {
    data class Asset(val name: String, val bytes: Long, val sha256: String)

    private val required = setOf("vi_VN-vais1000-medium.onnx", "tokens.txt",
        "lexicon-vi.txt", "vietnamese_tn.fst")

    fun verify(directory: File, trustedManifest: List<Asset>): File {
        require(trustedManifest.size == required.size &&
            trustedManifest.map { it.name }.toSet() == required)
        val root = directory.canonicalFile
        require(root.isDirectory)
        for (asset in trustedManifest) {
            require(asset.bytes in 1..2_147_483_648L)
            require(asset.sha256.matches(Regex("[a-fA-F0-9]{64}")))
            val file = File(root, asset.name).canonicalFile
            require(file.parentFile == root && file.isFile && file.length() == asset.bytes)
            val digest = MessageDigest.getInstance("SHA-256")
            var count = 0L
            file.inputStream().buffered().use { input ->
                val buffer = ByteArray(65536)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    count += n
                    require(count <= asset.bytes)
                    digest.update(buffer, 0, n)
                }
            }
            require(count == asset.bytes)
            val actual = digest.digest().joinToString("") { "%02x".format(it.toInt() and 255) }
            require(actual.equals(asset.sha256, ignoreCase = true)) { "Voice asset checksum mismatch" }
        }
        return root
    }
}
