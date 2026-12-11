package io.github.danielguillaumont.scout.util

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

/** "Read it to me": a thin wrapper around Android TextToSpeech. */
class Speaker(context: Context) : TextToSpeech.OnInitListener {
    private val tts = TextToSpeech(context.applicationContext, this)
    private var ready = false
    private var pending: String? = null

    override fun onInit(status: Int) {
        ready = status == TextToSpeech.SUCCESS
        if (ready) {
            tts.language = Locale.getDefault()
            tts.setSpeechRate(0.9f)
            pending?.let { speak(it) }
            pending = null
        }
    }

    fun speak(text: String) {
        if (!ready) {
            pending = text
            return
        }
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "scout")
    }

    fun stop() {
        tts.stop()
    }

    val isSpeaking: Boolean get() = ready && tts.isSpeaking

    fun shutdown() {
        tts.stop()
        tts.shutdown()
    }
}
