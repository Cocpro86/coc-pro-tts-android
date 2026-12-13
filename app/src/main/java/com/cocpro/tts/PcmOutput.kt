package com.cocpro.tts

import android.media.AudioFormat
import android.speech.tts.SynthesisCallback
import android.speech.tts.TextToSpeech
import java.util.concurrent.atomic.AtomicBoolean

/** Streams real runtime PCM with one Android callback lifecycle per request. */
internal object PcmOutput {
    fun deliver(samples: FloatArray, sampleRate: Int, callback: SynthesisCallback,
                cancelled: AtomicBoolean) =
        deliverSegments(sequenceOf(samples to sampleRate), callback, cancelled)

    fun deliverSegments(segments: Sequence<Pair<FloatArray, Int>>,
                        callback: SynthesisCallback, cancelled: AtomicBoolean) {
        if (cancelled.get()) return
        val capacity = minOf(callback.maxBufferSize, 8192) and -2
        if (capacity < 2) {
            callback.error(TextToSpeech.ERROR_OUTPUT)
            return
        }
        val buffer = ByteArray(capacity)
        var rate = 0
        try {
            val iterator = segments.iterator()
            while (!cancelled.get() && iterator.hasNext()) {
                val (samples, sampleRate) = iterator.next()
                if (cancelled.get()) return
                require(samples.isNotEmpty() && sampleRate in 8000..48000)
                if (rate == 0) {
                    if (callback.start(sampleRate, AudioFormat.ENCODING_PCM_16BIT, 1) != TextToSpeech.SUCCESS) return
                    rate = sampleRate
                }
                require(rate == sampleRate)
                var index = 0
                while (index < samples.size && !cancelled.get()) {
                    val count = minOf(capacity / 2, samples.size - index)
                    for (i in 0 until count) {
                        val value = samples[index + i]
                        require(value.isFinite())
                        val pcm = (value.coerceIn(-1f, 1f) * 32767f).toInt()
                        buffer[i * 2] = pcm.toByte()
                        buffer[i * 2 + 1] = (pcm shr 8).toByte()
                    }
                    if (callback.audioAvailable(buffer, 0, count * 2) != TextToSpeech.SUCCESS) return
                    index += count
                }
            }
            if (!cancelled.get()) {
                if (rate == 0) callback.error(TextToSpeech.ERROR_SYNTHESIS)
                else callback.done()
            }
        } catch (e: Exception) {
            if (!cancelled.get()) callback.error(TextToSpeech.ERROR_SYNTHESIS)
        }
    }
}
