package com.nvgps.app.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.nvgps.app.R

/** Códigos propios para distinguir errores de la búsqueda por voz. */
object VoiceSearchError {
    const val UNAVAILABLE = -100
    const val PERMISSION = -101
    const val NO_MATCH = -102
    const val GENERIC = -103
}

@Stable
class VoiceSearchState(
    val listening: Boolean,
    val start: () -> Unit,
    val stop: () -> Unit,
)

/** Búsqueda por voz con el reconocedor de Android. Pide permiso de micrófono al primer uso. */
@Composable
fun rememberVoiceSearch(
    localeTag: String,
    onResult: (String) -> Unit,
    onError: (Int) -> Unit,
): VoiceSearchState {
    val context = LocalContext.current
    var listening by remember { mutableStateOf(false) }
    var recognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }
    val onResultState = rememberUpdatedState(onResult)
    val onErrorState = rememberUpdatedState(onError)

    fun beginListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            listening = false
            onErrorState.value(VoiceSearchError.UNAVAILABLE)
            return
        }
        val engine = recognizer ?: SpeechRecognizer.createSpeechRecognizer(context).also { created ->
            created.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    listening = true
                }

                override fun onBeginningOfSpeech() = Unit

                override fun onRmsChanged(rmsdB: Float) = Unit

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() = Unit

                override fun onError(error: Int) {
                    listening = false
                    onErrorState.value(error)
                }

                override fun onResults(results: Bundle?) {
                    listening = false
                    val text = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    if (text.isNotEmpty()) {
                        onResultState.value(text)
                    } else {
                        onErrorState.value(VoiceSearchError.NO_MATCH)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) = Unit

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
            recognizer = created
            created
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
        }
        listening = true
        runCatching { engine.startListening(intent) }.onFailure {
            listening = false
            onErrorState.value(VoiceSearchError.UNAVAILABLE)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            beginListening()
        } else {
            onErrorState.value(VoiceSearchError.PERMISSION)
        }
    }

    val start: () -> Unit = {
        if (listening) {
            listening = false
            runCatching { recognizer?.stopListening() }
            runCatching { recognizer?.cancel() }
        } else {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                beginListening()
            } else {
                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    val stop: () -> Unit = {
        if (listening) {
            listening = false
        }
        runCatching { recognizer?.cancel() }
    }

    DisposableEffect(Unit) {
        onDispose {
            listening = false
            runCatching { recognizer?.destroy() }
            recognizer = null
        }
    }

    return VoiceSearchState(listening = listening, start = start, stop = stop)
}

/** Mensaje de error legible para un código de [SpeechRecognizer] o de [VoiceSearchError]. */
fun voiceSearchErrorMessage(errorCode: Int): Int = when (errorCode) {
    VoiceSearchError.UNAVAILABLE -> R.string.search_voice_unavailable
    VoiceSearchError.PERMISSION,
    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> R.string.search_voice_permission_denied
    VoiceSearchError.NO_MATCH,
    SpeechRecognizer.ERROR_NO_MATCH,
    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> R.string.search_voice_error
    else -> R.string.search_voice_error
}
