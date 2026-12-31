package com.example.audio

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

class VoiceFeedbackManager(context: Context) {
    private var tts: TextToSpeech? = null
    @Volatile
    private var ready = false

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale.US
                ready = true
            }
        }
    }

    fun speak(message: String) {
        if (!ready) return
        runCatching {
            tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "sonic_voice_feedback")
        }
    }

    fun release() {
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
        ready = false
    }
}
