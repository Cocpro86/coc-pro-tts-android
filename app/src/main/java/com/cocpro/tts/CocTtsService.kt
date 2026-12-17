package com.cocpro.tts

import android.speech.tts.*
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

class CocTtsService : TextToSpeechService() {
    private val lock = Any()
    private var active: AtomicBoolean? = null
    private val client by lazy { OnlineVoice(applicationContext) }
    private fun currentName() = "vi-VN-coc-" + client.voiceId

    override fun onIsLanguageAvailable(lang: String?, country: String?, variant: String?): Int {
        if (lang != "vie" && lang != "vi") return TextToSpeech.LANG_NOT_SUPPORTED
        if (!country.isNullOrEmpty() && country != "VNM" && country != "VN")
            return TextToSpeech.LANG_NOT_SUPPORTED
        if (!client.ready) return TextToSpeech.LANG_MISSING_DATA
        return if (country.isNullOrEmpty()) TextToSpeech.LANG_AVAILABLE else TextToSpeech.LANG_COUNTRY_AVAILABLE
    }
    override fun onGetLanguage(): Array<String> = arrayOf("vie", "VNM", "")
    override fun onLoadLanguage(lang: String?, country: String?, variant: String?): Int =
        onIsLanguageAvailable(lang, country, variant)
    override fun onGetVoices(): MutableList<Voice> = if (client.ready)
        mutableListOf(Voice(currentName(), Locale("vi","VN"), Voice.QUALITY_NORMAL,
            Voice.LATENCY_HIGH, true, emptySet<String>()))
        else mutableListOf()
    override fun onGetDefaultVoiceNameFor(lang: String?, country: String?, variant: String?): String? =
        if (onIsLanguageAvailable(lang, country, variant) >= TextToSpeech.LANG_AVAILABLE) currentName() else null
    override fun onLoadVoice(voiceName: String?): Int =
        if (client.ready && voiceName == currentName()) TextToSpeech.SUCCESS else TextToSpeech.ERROR
    override fun onStop() { synchronized(lock) { active?.set(true) } }
    override fun onSynthesizeText(request: SynthesisRequest, callback: SynthesisCallback) {
        val cancelled = AtomicBoolean(false)
        synchronized(lock) { active?.set(true); active = cancelled }
        try {
            if (onIsLanguageAvailable(request.language, request.country, request.variant) < TextToSpeech.LANG_AVAILABLE) {
                callback.error(TextToSpeech.ERROR_NOT_INSTALLED_YET); return
            }
            if (!request.voiceName.isNullOrEmpty() && request.voiceName != currentName()) {
                callback.error(TextToSpeech.ERROR_INVALID_REQUEST); return
            }
            val segments = VietnameseText.segments(request.charSequenceText, 240)
            val speed = (request.speechRate / 100f).coerceIn(0.5f, 2f)
            val audio = sequence {
                for (segment in segments) {
                    if (cancelled.get()) break
                    val pcm = client.synthesize(segment, speed)
                    if (cancelled.get()) break
                    yield(OnlineVoice.floats(pcm) to 24000)
                }
            }
            PcmOutput.deliverSegments(audio, callback, cancelled)
        } catch (_: Exception) {
            if (!cancelled.get()) callback.error(TextToSpeech.ERROR_NETWORK)
        } finally {
            synchronized(lock) { if (active === cancelled) active = null }
        }
    }
}
