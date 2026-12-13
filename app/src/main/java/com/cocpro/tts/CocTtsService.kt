package com.cocpro.tts

import android.speech.tts.SynthesisCallback
import android.speech.tts.SynthesisRequest
import android.speech.tts.TextToSpeech
import android.speech.tts.TextToSpeechService
import android.speech.tts.Voice
import java.util.Locale

/**
 * Platform registration only. No voice model is bundled.
 * Fails explicitly rather than pretending to synthesize speech.
 */
class CocTtsService : TextToSpeechService() {
    override fun onIsLanguageAvailable(lang: String?, country: String?, variant: String?): Int {
        return TextToSpeech.LANG_NOT_SUPPORTED
    }

    override fun onGetLanguage(): Array<String> = arrayOf("vie", "VNM", "")

    override fun onLoadLanguage(lang: String?, country: String?, variant: String?): Int {
        return TextToSpeech.LANG_NOT_SUPPORTED
    }

    override fun onGetVoices(): MutableList<Voice> = mutableListOf()

    override fun onGetDefaultVoiceNameFor(lang: String?, country: String?, variant: String?): String? = null

    override fun onLoadVoice(voiceName: String?): Int = TextToSpeech.ERROR

    override fun onStop() {
        // No synthesis worker exists in this scaffolding version.
    }

    override fun onSynthesizeText(request: SynthesisRequest, callback: SynthesisCallback) {
        callback.error(TextToSpeech.ERROR_NOT_INSTALLED_YET)
    }
}
