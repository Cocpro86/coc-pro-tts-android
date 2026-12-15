package com.cocpro.tts

import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteOrder
import kotlin.math.roundToInt

/** Preprocessing only. This does not infer a speaker embedding or clone a voice. */
internal object NanoReferenceAudio {
    fun decode(source: File, startSeconds: Double, seconds: Int = 5): FloatArray {
        require(startSeconds.isFinite() && startSeconds >= 0 && seconds in 3..8)
        val startUs = (startSeconds * 1_000_000).toLong()
        val endUs = startUs + seconds * 1_000_000L
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(source.absolutePath)
            val track = (0 until extractor.trackCount).firstOrNull {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: error("Không có track âm thanh")
            val format = extractor.getTrackFormat(track)
            extractor.selectTrack(track)
            extractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            val decoder = MediaCodec.createDecoderByType(requireNotNull(format.getString(MediaFormat.KEY_MIME)))
            codec = decoder
            decoder.configure(format, null, null, 0)
            decoder.start()
            val info = MediaCodec.BufferInfo()
            var rate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            var encoding = AudioFormat.ENCODING_PCM_16BIT
            val values = ArrayList<Float>()
            var inputDone = false
            var done = false
            val deadline = android.os.SystemClock.elapsedRealtime() + 30_000
            while (!done) {
                check(android.os.SystemClock.elapsedRealtime() < deadline) { "Hết thời gian giải mã" }
                check(!Thread.currentThread().isInterrupted) { "Đã hủy" }
                if (!inputDone) {
                    val index = decoder.dequeueInputBuffer(10_000)
                    if (index >= 0) {
                        val buffer = requireNotNull(decoder.getInputBuffer(index))
                        buffer.clear()
                        val timestamp = extractor.sampleTime
                        val n = if (timestamp < 0) -1 else extractor.readSampleData(buffer, 0)
                        if (n < 0) {
                            decoder.queueInputBuffer(index, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            decoder.queueInputBuffer(index, 0, n, timestamp, 0)
                            extractor.advance()
                        }
                    }
                }
                val index = decoder.dequeueOutputBuffer(info, 10_000)
                if (index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    val f = decoder.outputFormat
                    val newRate = f.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    check(values.isEmpty() || newRate == rate) { "Tần số mẫu thay đổi" }
                    rate = newRate
                    channels = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    encoding = if (f.containsKey(MediaFormat.KEY_PCM_ENCODING)) f.getInteger(MediaFormat.KEY_PCM_ENCODING)
                        else AudioFormat.ENCODING_PCM_16BIT
                } else if (index >= 0) {
                    try {
                        if (info.size > 0 && info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) {
                            require(rate in 8000..192000 && channels in 1..8)
                            val width = when (encoding) {
                                AudioFormat.ENCODING_PCM_16BIT -> 2
                                AudioFormat.ENCODING_PCM_FLOAT -> 4
                                else -> error("Định dạng PCM không hỗ trợ")
                            }
                            val output = requireNotNull(decoder.getOutputBuffer(index)).order(ByteOrder.LITTLE_ENDIAN)
                            output.position(info.offset)
                            output.limit(info.offset + info.size)
                            val frames = info.size / (channels * width)
                            for (frame in 0 until frames) {
                                val timeUs = info.presentationTimeUs + frame * 1_000_000L / rate
                                if (timeUs >= endUs) { done = true; break }
                                var sum = 0f
                                repeat(channels) {
                                    sum += if (width == 2) output.short / 32768f else output.float
                                }
                                if (timeUs >= startUs) {
                                    val mono = sum / channels
                                    values.add(if (mono.isFinite()) mono.coerceIn(-1f, 1f) else 0f)
                                    require(values.size <= rate * (seconds + 1)) { "Mẫu quá dài" }
                                }
                            }
                        }
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) done = true
                    } finally {
                        decoder.releaseOutputBuffer(index, false)
                    }
                }
            }
            require(values.size >= rate * 3) { "Đoạn mẫu phải dài ít nhất 3 giây" }
            // Linear interpolation is an initial resampler, not verified SDK parity.
            val count = (values.size.toLong() * 24000 / rate).toInt().coerceAtMost(seconds * 24000)
            return FloatArray(count) { i ->
                val pos = i.toDouble() * rate / 24000
                val left = pos.toInt().coerceAtMost(values.lastIndex)
                val right = (left + 1).coerceAtMost(values.lastIndex)
                (values[left] + (values[right] - values[left]) * (pos - left)).toFloat()
            }
        } finally {
            try { codec?.release() } finally { extractor.release() }
        }
    }

    fun writeWav(target: File, pcm: FloatArray) {
        require(pcm.size in 72000..192000)
        val tmp = File.createTempFile("nano-", ".part", requireNotNull(target.parentFile))
        try {
            FileOutputStream(tmp).use { out ->
                fun ascii(s: String) { out.write(s.toByteArray(Charsets.US_ASCII)) }
                fun le(n: Int, bytes: Int) { repeat(bytes) { out.write(n ushr (it * 8) and 255) } }
                ascii("RIFF"); le(36 + pcm.size * 2, 4); ascii("WAVE")
                ascii("fmt "); le(16, 4); le(1, 2); le(1, 2)
                le(24000, 4); le(48000, 4); le(2, 2); le(16, 2)
                ascii("data"); le(pcm.size * 2, 4)
                for (v in pcm) le((v.coerceIn(-1f, 1f) * 32767).roundToInt(), 2)
                out.fd.sync()
            }
            android.system.Os.rename(tmp.absolutePath, target.absolutePath)
        } finally { tmp.delete() }
    }
}
