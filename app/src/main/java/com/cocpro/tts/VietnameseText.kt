package com.cocpro.tts

import java.text.Normalizer

/** Unicode normalization and bounded chunks for a future local synthesizer. */
internal object VietnameseText {
    fun normalize(text: CharSequence): String =
        Normalizer.normalize(text.toString(), Normalizer.Form.NFC)
            .replace(Regex("[\\p{Cc}\\p{Z}]+"), " ")
            .trim()

    fun segments(text: CharSequence, limit: Int = 240): List<String> {
        require(limit >= 16)
        val normalized = normalize(text)
        val result = mutableListOf<String>()
        var start = 0
        while (start < normalized.length) {
            var end = minOf(start + limit, normalized.length)
            if (end < normalized.length) {
                val boundary = (end - 1 downTo start + limit / 2)
                    .firstOrNull { normalized[it] in ".!?;:… " }
                if (boundary != null) end = boundary + 1
                if (Character.isHighSurrogate(normalized[end - 1])) end--
            }
            val part = normalized.substring(start, end).trim()
            if (part.isNotEmpty()) result.add(part)
            start = end
        }
        return result
    }
}
