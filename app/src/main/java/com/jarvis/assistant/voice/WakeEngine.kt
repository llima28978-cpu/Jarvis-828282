package com.jarvis.assistant.voice

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.RecognitionListener
import org.vosk.android.SpeechService
import java.io.File
import kotlin.concurrent.thread

/**
 * Escuta offline contínua (Vosk). Serve para ouvir "Ei, Jarvis", "Pare" e "Confirmar" sem internet.
 * Para liberar o microfone ao reconhecimento do Google, pause() encerra a captura de verdade.
 * Use apenas na thread principal.
 */
class WakeEngine(
    @Suppress("unused") private val context: Context,
    private val onResult: (List<String>) -> Unit,
    private val onPartial: (String) -> Unit,
    private val onProblem: (String) -> Unit,
) {
    private val main = Handler(Looper.getMainLooper())
    private var model: Model? = null
    private var recognizer: Recognizer? = null
    private var service: SpeechService? = null
    private var accept = false
    private var loading = false

    fun load(dir: File, done: (Boolean) -> Unit) {
        if (model != null) { done(true); return }
        if (loading) return
        loading = true
        thread(name = "vosk-load") {
            val loaded = runCatching { Model(dir.absolutePath) }.getOrNull()
            main.post {
                loading = false
                model = loaded
                done(loaded != null)
            }
        }
    }

    fun resume() {
        val m = model ?: return
        if (service != null) return
        try {
            val r = Recognizer(m, 16000f)
            val s = SpeechService(r, 16000f)
            recognizer = r
            service = s
            accept = true
            if (!s.startListening(listener)) {
                pause()
                onProblem("O microfone está ocupado. Tente de novo.")
            }
        } catch (e: Exception) {
            pause()
            onProblem("Não consegui abrir o microfone para a escuta offline.")
        }
    }

    /** Encerra a captura e libera o microfone. */
    fun pause() {
        accept = false
        runCatching { service?.stop() }
        runCatching { service?.shutdown() }
        runCatching { recognizer?.close() }
        service = null
        recognizer = null
    }

    /** Descarta o que o microfone captou até agora (por exemplo, a voz do próprio Jarvis). */
    fun flush() {
        runCatching { service?.reset() }
    }

    fun release() {
        pause()
        runCatching { model?.close() }
        model = null
    }

    private fun field(json: String?, key: String): String? =
        runCatching { JSONObject(json ?: return null).optString(key) }.getOrNull()?.takeIf { it.isNotBlank() }

    private val listener = object : RecognitionListener {
        override fun onPartialResult(hypothesis: String?) {
            if (accept) field(hypothesis, "partial")?.let(onPartial)
        }

        override fun onResult(hypothesis: String?) {
            if (accept) field(hypothesis, "text")?.let { onResult(listOf(it)) }
        }

        override fun onFinalResult(hypothesis: String?) {}

        override fun onError(exception: Exception?) {
            onProblem("Erro na escuta offline: ${exception?.message ?: "desconhecido"}")
        }

        override fun onTimeout() {}
    }
}
