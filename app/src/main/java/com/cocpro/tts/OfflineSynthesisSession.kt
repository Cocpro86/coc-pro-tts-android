package com.cocpro.tts

import android.speech.tts.SynthesisCallback
import android.speech.tts.TextToSpeech
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

/** Request-scoped bridge; model approval remains the caller's responsibility. */
internal object OfflineSynthesisSession {
    fun run(
        pack: File,
        trustedManifest: List<VerifiedVoicePack.Asset>,
        text: CharSequence,
        speed: Float,
        callback: SynthesisCallback,
        cancelled: AtomicBoolean
    ) {
        if (cancelled.get()) return
        val segments = VietnameseText.segments(text)
        if (segments.isEmpty() || !speed.isFinite() || speed !in 0.5f..2f) {
            callback.error(TextToSpeech.ERROR_INVALID_REQUEST)
            return
        }
        val runtime = try {
            VietnameseOfflineRuntime.open(pack, trustedManifest)
        } catch (e: Exception) {
            if (!cancelled.get()) callback.error(TextToSpeech.ERROR_NOT_INSTALLED_YET)
            return
        } catch (e: LinkageError) {
            if (!cancelled.get()) callback.error(TextToSpeech.ERROR_SERVICE)
            return
        }
        runtime.use { engine ->
            val audio = sequence {
                for (segment in segments) {
                    if (cancelled.get()) break
                    val result = engine.synthesizeSegment(segment, speed, cancelled) ?: break
                    yield(result.samples to result.sampleRate)
                }
            }
            PcmOutput.deliverSegments(audio, callback, cancelled)
        }
    }
}
