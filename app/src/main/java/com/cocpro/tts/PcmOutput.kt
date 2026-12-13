package com.cocpro.tts

import android.media.AudioFormat
import android.speech.tts.SynthesisCallback
import android.speech.tts.TextToSpeech
import java.util.concurrent.atomic.AtomicBoolean

/** Delivers real mono PCM from a future local runtime; never generates placeholder audio. */
internal object PcmOutput {
    fun deliver(samples: FloatArray, sampleRate: Int, callback: SynthesisCallback,
                cancelled: AtomicBoolean) {
        if (cancelled.get()) return
        if (samples.isEmpty() || sampleRate !in 8000..48000) {
            callback.error(TextToSpeech.ERROR_SYNTHESIS)
            return
        }
        val capacity = minOf(callback.maxBufferSize, 8192) and -2
        if (capacity < 2) {
            callback.error(TextToSpeech.ERROR_OUTPUT)
            return
        }
        if (callback.start(sampleRate, AudioFormat.ENCODING_PCM_16BIT, 1) != TextToSpeech.SUCCESS) return
        val buffer = ByteArray(capacity)
        var index = 0
        while (index < samples.size && !cancelled.get()) {
            val count = minOf(capacity / 2, samples.size - index)
            for (i in 0 until count) {
                val value = samples[index + i]
                val pcm = if (!value.isFinite()) 0 else (value.coerceIn(-1f, 1f) * 32767f).toInt()
                buffer[i * 2] = pcm.toByte()
                buffer[i * 2 + 1] = (pcm shr 8).toByte()
            }
            if (callback.audioAvailable(buffer, 0, count * 2) != TextToSpeech.SUCCESS) return
            index += count
        }
        if (!cancelled.get()) callback.done()
    }
}
