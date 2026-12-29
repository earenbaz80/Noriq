package com.nvgps.app.navigation

import android.content.Context
import android.media.AudioAttributes
import android.speech.tts.TextToSpeech
import android.util.Log
import java.util.Locale

/** Voz de navegación con el motor de texto a voz de Android. */
class VoiceGuidance(context: Context) {
    private var tts: TextToSpeech? = null
    private var ready = false
    private var released = false
    private val pending = ArrayDeque<Pair<String, Boolean>>()

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (!released) {
                if (status == TextToSpeech.SUCCESS) {
                    val engine = tts
                    if (engine != null) {
                        configureEngine(engine)
                    }
                } else {
                    Log.w(TAG, "Texto a voz no disponible (código $status)")
                    pending.clear()
                }
            }
        }
    }

    private fun configureEngine(engine: TextToSpeech) {
        val templates = VoiceTemplates.forLocale(Locale.getDefault())
        var result = engine.setLanguage(VoiceTemplates.ttsLocale(templates.variant))
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            result = engine.setLanguage(Locale.forLanguageTag("es-ES"))
        }
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            result = engine.setLanguage(Locale.getDefault())
        }
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            Log.w(TAG, "No hay una voz instalada para la navegación")
            pending.clear()
            return
        }
        engine.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build(),
        )
        engine.setSpeechRate(1.0f)
        ready = true
        Log.d(TAG, "Voz lista: ${engine.language ?: Locale.getDefault()} (variante ${templates.variant.tag})")
        while (pending.isNotEmpty()) {
            val (text, flush) = pending.removeFirst()
            speakNow(text, flush)
        }
    }

    fun speak(text: String, flush: Boolean = false) {
        if (text.isBlank() || released) return
        Log.d(TAG, "Voz: $text")
        if (!ready) {
            if (pending.size >= 4) pending.removeFirst()
            pending.addLast(text to flush)
            return
        }
        speakNow(text, flush)
    }

    private fun speakNow(text: String, flush: Boolean) {
        val engine = tts ?: return
        val mode = if (flush) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
        engine.speak(text, mode, null, "nvgps-${System.nanoTime()}")
    }

    fun stop() {
        pending.clear()
        if (ready) {
            runCatching { tts?.stop() }
        }
    }

    fun shutdown() {
        released = true
        pending.clear()
        tts?.let { engine ->
            runCatching { engine.stop() }
            runCatching { engine.shutdown() }
        }
        tts = null
        ready = false
    }

    companion object {
        private const val TAG = "NvGpsVoice"
    }
}
