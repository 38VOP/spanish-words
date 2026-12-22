package com.oleg.spanishwords

import android.content.Context
import android.speech.tts.TextToSpeech
import android.util.Log
import java.util.Locale

/** Іспанська вимова через системний синтезатор мовлення Android. */
class Speaker(context: Context) {
    private var ready = false
    private var pending: String? = null
    private val tts = TextToSpeech(context.applicationContext, ::onInit)

    /** Нове слово перериває попереднє. До готовності синтезатора пам'ятається лише останнє. */
    fun speak(text: String) {
        if (!ready) {
            pending = text
            return
        }
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, text)
    }

    fun shutdown() = tts.shutdown()

    private fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) {
            Log.w(TAG, "TTS недоступний: $status")
            return
        }
        // Порядок з v2.2: Іспанія, Мексика, далі будь-яка іспанська.
        val locale = listOf(Locale("es", "ES"), Locale("es", "MX"))
            .firstOrNull { tts.isLanguageAvailable(it) >= TextToSpeech.LANG_COUNTRY_AVAILABLE }
            ?: Locale("es")
        val result = tts.setLanguage(locale)
        if (result < TextToSpeech.LANG_AVAILABLE) {
            Log.w(TAG, "Немає іспанського голосу: $result")
            return
        }
        Log.i(TAG, "Голос: ${tts.voice?.name}, ${tts.voice?.locale}")
        tts.setSpeechRate(0.85f)
        ready = true
        pending?.let(::speak)
        pending = null
    }

    private companion object {
        const val TAG = "Speaker"
    }
}
