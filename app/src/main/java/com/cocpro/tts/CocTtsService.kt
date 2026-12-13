package com.cocpro.tts

import android.speech.tts.SynthesisCallback
import android.speech.tts.SynthesisRequest
import android.speech.tts.TextToSpeech
import android.speech.tts.TextToSpeechService
import android.speech.tts.Voice
import java.io.File
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

/** Only advertise an independently approved installed voice. */
class CocTtsService : TextToSpeechService() {
    private val lock = Any()
    private var active: AtomicBoolean? = null
    private val voiceName = "vi-VN-vais1000"
    // Fail closed until upstream weight licensing and hashes are independently verified.
    private val approvedManifest: List<VerifiedVoicePack.Asset> = emptyList()
    private val pack: File get() = File(filesDir, "voices/vais1000")

    private fun installed(): Boolean = approvedManifest.isNotEmpty() &&
        approvedManifest.all { File(pack, it.name).let { f -> f.isFile && f.length() == it.bytes } }

    override fun onIsLanguageAvailable(lang: String?, country: String?, variant: String?): Int {
        if (lang != "vie" && lang != "vi") return TextToSpeech.LANG_NOT_SUPPORTED
        if (!country.isNullOrEmpty() && country != "VNM" && country != "VN")
            return TextToSpeech.LANG_NOT_SUPPORTED
        if (!installed()) return TextToSpeech.LANG_MISSING_DATA
        return if (country.isNullOrEmpty()) TextToSpeech.LANG_AVAILABLE else TextToSpeech.LANG_COUNTRY_AVAILABLE
    }

    override fun onGetLanguage(): Array<String> = arrayOf("vie", "VNM", "")
    override fun onLoadLanguage(lang: String?, country: String?, variant: String?): Int =
        onIsLanguageAvailable(lang, country, variant)

    override fun onGetVoices(): MutableList<Voice> = if (installed())
        mutableListOf(Voice(voiceName, Locale("vi", "VN"), Voice.QUALITY_NORMAL,
            Voice.LATENCY_NORMAL, false, emptySet<String>()))
        else mutableListOf()

    override fun onGetDefaultVoiceNameFor(lang: String?, country: String?, variant: String?): String? =
        if (onIsLanguageAvailable(lang, country, variant) >= TextToSpeech.LANG_AVAILABLE) voiceName else null

    override fun onLoadVoice(voiceName: String?): Int =
        if (voiceName == this.voiceName && installed()) TextToSpeech.SUCCESS else TextToSpeech.ERROR

    override fun onStop() {
        synchronized(lock) { active?.set(true) }
    }

    override fun onSynthesizeText(request: SynthesisRequest, callback: SynthesisCallback) {
        val cancelled = AtomicBoolean(false)
        synchronized(lock) { active?.set(true); active = cancelled }
        try {
            if (onIsLanguageAvailable(request.language, request.country, request.variant) < TextToSpeech.LANG_AVAILABLE) {
                if (!cancelled.get()) callback.error(
                    if (onIsLanguageAvailable(request.language, request.country, request.variant) == TextToSpeech.LANG_MISSING_DATA)
                        TextToSpeech.ERROR_NOT_INSTALLED_YET else TextToSpeech.ERROR_INVALID_REQUEST
                )
                return
            }
            if (!request.voiceName.isNullOrEmpty() && request.voiceName != voiceName) {
                if (!cancelled.get()) callback.error(TextToSpeech.ERROR_INVALID_REQUEST)
                return
            }
            OfflineSynthesisSession.run(pack, approvedManifest, request.charSequenceText,
                (request.speechRate / 100f).coerceIn(0.5f, 2f), callback, cancelled)
        } catch (e: Exception) {
            if (!cancelled.get()) callback.error(TextToSpeech.ERROR_SYNTHESIS)
        } catch (e: LinkageError) {
            if (!cancelled.get()) callback.error(TextToSpeech.ERROR_SERVICE)
        } finally {
            synchronized(lock) { if (active === cancelled) active = null }
        }
    }
}
