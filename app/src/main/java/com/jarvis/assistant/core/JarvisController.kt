package com.jarvis.assistant.core

import android.content.Context
import com.jarvis.assistant.actions.ToolExecutor
import com.jarvis.assistant.ai.Agent
import com.jarvis.assistant.data.MemoryStore
import com.jarvis.assistant.data.Prefs
import com.jarvis.assistant.voice.ModelManager
import com.jarvis.assistant.voice.Speaker
import com.jarvis.assistant.voice.SpeechEngine
import com.jarvis.assistant.voice.WakeEngine
import kotlinx.coroutines.*
import org.json.JSONObject

/** Orquestra voz, IA e ações. Tudo roda na thread principal; rede vai para Dispatchers.IO. */
class JarvisController(context: Context) {
    private val app = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    val prefs = Prefs(app)
    val memory = MemoryStore(app)
    private val speaker = Speaker(app, prefs)
    private val tools = ToolExecutor(app, memory, prefs, ::confirm, ::changeVoice) { AuthGate.check() }
    private val agent = Agent(prefs, memory, tools)
    private val speech = SpeechEngine(app, ::onHeard, ::onPartial) { UiState.status = it }

    init {
        speech.onLevel = { UiState.level = UiState.level * 0.6f + it * 0.4f }
    }

    // Escuta offline (opcional). O Google só fica ligado enquanto se espera um comando falado.
    private var wake: WakeEngine? = null
    private var googleActive = true

    private var job: Job? = null
    private var pendingAnswer: CompletableDeferred<Boolean>? = null
    private var followUpUntil = 0L
    private var speakingText = ""
    var running = false
        private set

    fun start() {
        if (running) return
        running = true
        UiState.status = ""
        UiState.mode = Mode.IDLE
        speech.start()
        googleActive = true
        if (prefs.offlineWake) startWake()
    }

    fun shutdown() {
        running = false
        stopAll()
        speech.stop()
        wake?.release()
        wake = null
        googleActive = true
        UiState.mode = Mode.OFF
    }

    /** Toque na esfera: interrompe, ou abre uma janela de escuta sem precisar da palavra de ativação. */
    fun tapOrb() {
        if (!running) return
        if (UiState.mode == Mode.SPEAKING || UiState.mode == Mode.THINKING) stopAll() else listenNow()
    }

    fun listenNow() {
        val window = if (prefs.continuous) 120_000L else 10_000L
        followUpUntil = System.currentTimeMillis() + window
        UiState.mode = Mode.LISTENING
        useGoogle(true)
        // Volta ao repouso quando a janela de conversa expira em silêncio.
        scope.launch {
            delay(window + 100)
            if (UiState.mode == Mode.LISTENING && pendingAnswer == null && System.currentTimeMillis() >= followUpUntil) {
                UiState.mode = Mode.IDLE
                useGoogle(false)
            }
        }
    }

    fun stopAll() {
        useGoogle(false)
        pendingAnswer?.complete(false)
        job?.cancel()
        speaker.stop()
        speakingText = ""
        followUpUntil = 0
        UiState.pending = null
        UiState.mode = if (running) Mode.IDLE else Mode.OFF
    }

    fun answerPending(ok: Boolean) {
        speaker.stop()
        pendingAnswer?.complete(ok)
    }

    private fun onPartial(text: String) {
        if (UiState.mode == Mode.SPEAKING && TextRules.interruptsSpeech(text, speakingText)) interrupt()
    }

    private fun interrupt() {
        // Durante uma confirmação, "pare" cancela a ação.
        if (pendingAnswer?.isActive == true) answerPending(false) else stopAll()
        restartListening()
    }

    private fun onHeard(alternatives: List<String>) {
        val first = alternatives.firstOrNull() ?: return
        // Enquanto fala, ignora tudo menos "pare" (evita que o Jarvis obedeça à própria voz).
        if (UiState.mode == Mode.SPEAKING) {
            if (alternatives.any { TextRules.interruptsSpeech(it, speakingText) }) interrupt()
            return
        }
        val waiting = pendingAnswer
        if (waiting != null && waiting.isActive) {
            UiState.heard = first
            TextRules.confirmation(first)?.let { waiting.complete(it) }
            return
        }
        if (UiState.mode == Mode.THINKING) {
            if (alternatives.any { TextRules.isStop(it) }) stopAll()
            return
        }
        val afterWake = alternatives.firstNotNullOfOrNull { TextRules.afterWakeWord(it) }
        val inFollowUp = System.currentTimeMillis() < followUpUntil
        val command = when {
            afterWake != null -> afterWake
            inFollowUp -> first
            else -> { UiState.mode = Mode.IDLE; return }
        }
        if (command.isBlank()) {
            job = scope.launch { say("Sim, estou ouvindo."); listenNow() }
            return
        }
        if (TextRules.endsConversation(command)) { UiState.heard = command; stopAll(); return }
        if (TextRules.isStop(command)) { stopAll(); return }
        handle(command)
    }

    private fun handle(command: String) {
        followUpUntil = 0
        useGoogle(false)
        UiState.heard = command
        UiState.reply = ""
        UiState.mode = Mode.THINKING
        job?.cancel()
        job = scope.launch {
            val answer = try {
                val local = LocalCommands.parse(command)
                if (local == null) agent.ask(command) else {
                    val result = tools.run(local.tool, JSONObject(local.args))
                    // Se não era o nome de um app, deixa a IA interpretar o pedido.
                    if (local.tool == "abrir_app" && result.startsWith("FALHA") && prefs.apiKey.isNotBlank()) agent.ask(command)
                    else result.removePrefix("FALHA: ")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                "Não consegui concluir: ${e.message ?: e.javaClass.simpleName}"
            }
            say(answer)
            listenNow()
        }
    }

    private suspend fun say(text: String) {
        UiState.reply = text
        UiState.mode = Mode.SPEAKING
        speakingText = text
        speaker.speak(text)
        speakingText = ""
        // Descarta o que o microfone captou da própria fala.
        restartListening()
        delay(250)
        UiState.mode = Mode.IDLE
    }

    /** Confirmação feita pelo código, e não pela IA: nada sensível é executado sem o "confirmar". */
    private suspend fun confirm(description: String): Boolean {
        val answer = CompletableDeferred<Boolean>()
        pendingAnswer = answer
        UiState.pending = description
        try {
            say("$description Diga confirmar ou cancelar.")
            if (!answer.isCompleted) UiState.mode = Mode.LISTENING
            return withTimeoutOrNull(30_000) { answer.await() } ?: false
        } finally {
            pendingAnswer = null
            UiState.pending = null
            if (currentCoroutineContext().isActive) UiState.mode = Mode.THINKING
        }
    }

    /** Com a escuta offline ativa, o Google só entra para ouvir o comando; o resto fica com o Vosk. */
    private fun useGoogle(on: Boolean) {
        val w = wake ?: return
        if (on == googleActive) return
        googleActive = on
        if (on) {
            w.pause()
            speech.start()
        } else {
            speech.stop()
            // Dá um instante para o microfone ser liberado antes de o Vosk assumir.
            scope.launch {
                delay(300)
                if (!googleActive && running) w.resume()
            }
        }
    }

    private fun restartListening() {
        if (wake == null || googleActive) speech.restart() else wake?.flush()
    }

    fun setOfflineWake(on: Boolean) {
        prefs.offlineWake = on
        if (!running) return
        if (on) startWake() else {
            wake?.release()
            wake = null
            googleActive = true
            speech.start()
        }
    }

    private fun startWake() {
        if (wake != null) return
        scope.launch {
            if (!ModelManager.installed(app)) {
                UiState.status = "Baixando o modelo de voz offline..."
                if (!ModelManager.download(app) { UiState.status = it }) {
                    prefs.offlineWake = false
                    UiState.status = "Não consegui baixar o modelo. Segue o reconhecimento do Google."
                    return@launch
                }
            }
            val engine = WakeEngine(app, ::onHeard, ::onPartial) { UiState.status = it }
            engine.load(ModelManager.dir(app)) { ok ->
                if (!ok || !running) {
                    if (!ok) { prefs.offlineWake = false; UiState.status = "Falha ao carregar o modelo offline." }
                    engine.release()
                    return@load
                }
                wake = engine
                googleActive = true
                UiState.status = ""
                useGoogle(false)
            }
        }
    }

    private fun changeVoice(): String = speaker.nextVoice()

    fun clearConversation() = agent.reset()
}
