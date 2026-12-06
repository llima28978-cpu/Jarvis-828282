package com.jarvis.assistant.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.jarvis.assistant.core.UiState
import com.jarvis.assistant.data.Prefs
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale

/** Text-to-Speech em pt-BR, com tom grave. O Android não informa o gênero das vozes. */
class Speaker(context: Context, private val prefs: Prefs) {
    private val ready = CompletableDeferred<Boolean>()
    private var current: CompletableDeferred<Unit>? = null
    private var currentId = ""
    private lateinit var tts: TextToSpeech
    private val natural = GeminiVoice(prefs)

    init {
        tts = TextToSpeech(context) { status ->
            val ok = status == TextToSpeech.SUCCESS
            if (ok) {
                tts.language = Locale("pt", "BR")
                tts.setPitch(0.82f)
                tts.setSpeechRate(1.05f)
                // "ptd" costuma ser a voz masculina do Google TTS; se não for, diga "trocar voz".
                val list = voices()
                (list.firstOrNull { it.name == prefs.voice }
                    ?: list.firstOrNull { it.name.contains("-ptd-") && !it.isNetworkConnectionRequired })
                    ?.let { tts.voice = it }
                tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) = finish(utteranceId)
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) = finish(utteranceId)
                    override fun onStop(utteranceId: String?, interrupted: Boolean) = finish(utteranceId)
                })
            }
            ready.complete(ok)
        }
    }

    private fun finish(id: String?) {
        if (id == currentId) current?.complete(Unit)
    }

    private fun voices(): List<Voice> = runCatching {
        tts.voices.orEmpty()
            .filter { it.locale.language == "pt" && it.locale.country == "BR" }
            .filter { !it.features.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) }
            .sortedBy { it.name }
    }.getOrDefault(emptyList())

    suspend fun speak(text: String) {
        if (prefs.naturalVoice && prefs.apiKey.isNotBlank()) {
            if (natural.speak(text)) return
            UiState.status = "Voz natural indisponível, usando a voz do Android."
        }
        speakWithAndroid(text)
    }

    private suspend fun speakWithAndroid(text: String) {
        if (withTimeoutOrNull(5000) { ready.await() } != true) return
        val done = CompletableDeferred<Unit>()
        current = done
        currentId = "j${System.nanoTime()}"
        val safe = text.take(TextToSpeech.getMaxSpeechInputLength() - 1)
        if (tts.speak(safe, TextToSpeech.QUEUE_FLUSH, null, currentId) != TextToSpeech.SUCCESS) return
        withTimeoutOrNull(3000L + safe.length * 120L) { done.await() }
    }

    fun stop() {
        natural.stop()
        if (ready.isCompleted) tts.stop()
        current?.complete(Unit)
    }

    fun nextVoice(): String {
        if (prefs.naturalVoice && prefs.apiKey.isNotBlank()) {
            val all = GeminiVoice.VOICES
            val next = all[(all.indexOf(prefs.geminiVoice) + 1) % all.size]
            prefs.geminiVoice = next
            return "Agora estou com a voz $next."
        }
        val list = voices()
        if (list.size < 2) return "Só há uma voz em português instalada. Baixe outras nas configurações de conversão de texto em voz."
        val index = (list.indexOfFirst { it.name == tts.voice?.name } + 1) % list.size
        tts.voice = list[index]
        prefs.voice = list[index].name
        return "Esta é a voz ${index + 1} de ${list.size}."
    }
}
