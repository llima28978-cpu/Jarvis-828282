package com.jarvis.assistant.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

/**
 * Escuta contínua sobre o SpeechRecognizer do Android: cada sessão termina sozinha,
 * então uma nova é aberta em seguida. Use apenas na thread principal.
 */
class SpeechEngine(
    private val context: Context,
    private val onResult: (List<String>) -> Unit,
    private val onPartial: (String) -> Unit,
    private val onProblem: (String) -> Unit,
) {
    /** Recebe o volume da voz (0 a 1) enquanto o Google escuta. */
    var onLevel: (Float) -> Unit = {}

    private val handler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var active = false
    private var failures = 0
    private val begin = Runnable { listen() }

    fun start() {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onProblem("Este aparelho não tem serviço de reconhecimento de voz. Instale o app Google.")
            return
        }
        active = true
        schedule(0)
    }

    fun stop() {
        active = false
        handler.removeCallbacks(begin)
        release()
    }

    fun restart() {
        if (!active) return
        release()
        schedule(200)
    }

    private fun release() {
        recognizer?.setRecognitionListener(null)
        recognizer?.destroy()
        recognizer = null
    }

    private fun schedule(delayMs: Long) {
        handler.removeCallbacks(begin)
        if (active) handler.postDelayed(begin, delayMs)
    }

    private fun listen() {
        if (!active) return
        release()
        val r = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = r
        r.setRecognitionListener(listener)
        r.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 4))
    }

    private fun Bundle?.texts(): List<String> =
        this?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty().filter { it.isNotBlank() }

    private val listener = object : RecognitionListener {
        override fun onResults(results: Bundle?) {
            failures = 0
            val texts = results.texts()
            if (texts.isNotEmpty()) onResult(texts)
            schedule(150)
        }

        override fun onPartialResults(partialResults: Bundle?) {
            partialResults.texts().firstOrNull()?.let(onPartial)
        }

        override fun onError(error: Int) {
            when (error) {
                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> schedule(200)
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                    onProblem("Sem acesso ao microfone. Abra o Jarvis e confira a permissão.")
                    schedule(5000)
                }
                else -> {
                    failures++
                    if (failures >= 3) onProblem("Reconhecimento de voz instável (erro $error). Confira a internet.")
                    schedule(minOf(500L * failures, 8000L))
                }
            }
        }

        override fun onReadyForSpeech(params: Bundle?) { onProblem("") }
        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) { onLevel(((rmsdB + 2f) / 12f).coerceIn(0f, 1f)) }
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {}
        override fun onEvent(eventType: Int, params: Bundle?) {}
    }
}
