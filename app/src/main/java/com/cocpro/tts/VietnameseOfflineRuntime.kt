package com.cocpro.tts

import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig
import java.io.Closeable
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Experimental native runtime adapter. Only open an approved, verified voice pack.
 * Not yet wired into the Android TTS service; no fallback or synthetic placeholder.
 */
internal class VietnameseOfflineRuntime private constructor(private val engine: OfflineTts) : Closeable {
    private var closed = false
    data class Audio(val samples: FloatArray, val sampleRate: Int)

    @Synchronized
    fun synthesizeSegment(text: String, speed: Float, cancelled: AtomicBoolean): Audio? {
        check(!closed)
        require(speed.isFinite() && speed in 0.5f..2f)
        val normalized = VietnameseText.normalize(text)
        require(normalized.isNotBlank() && normalized.length <= 240)
        if (cancelled.get()) return null
        val audio = engine.generateWithCallback(normalized, 0, speed) {
            if (cancelled.get()) 0 else 1
        }
        if (cancelled.get()) return null
        require(audio.sampleRate in 8000..48000 && audio.samples.isNotEmpty())
        require(audio.samples.all { it.isFinite() })
        return Audio(audio.samples, audio.sampleRate)
    }

    @Synchronized
    override fun close() {
        if (!closed) {
            closed = true
            engine.release()
        }
    }

    companion object {
        fun open(pack: File, trustedManifest: List<VerifiedVoicePack.Asset>): VietnameseOfflineRuntime {
            val root = VerifiedVoicePack.verify(pack, trustedManifest)
            require(root.isDirectory)
            fun asset(name: String): String {
                val file = File(root, name).canonicalFile
                require(file.parentFile == root && file.isFile && file.length() > 0) {
                    "Missing approved voice asset: " + name
                }
                return file.absolutePath
            }
            val config = OfflineTtsConfig(
                model = OfflineTtsModelConfig(
                    vits = OfflineTtsVitsModelConfig(
                        model = asset("vi_VN-vais1000-medium.onnx"),
                        tokens = asset("tokens.txt"),
                        lexicon = asset("lexicon-vi.txt")
                    ),
                    numThreads = 2,
                    debug = false
                ),
                ruleFsts = asset("vietnamese_tn.fst")
            )
            return VietnameseOfflineRuntime(OfflineTts(config = config))
        }
    }
}
