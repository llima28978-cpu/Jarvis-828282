package com.jarvis.assistant.actions

import android.content.Context
import com.jarvis.assistant.core.Panel
import com.jarvis.assistant.core.UiState
import com.jarvis.assistant.data.MemoryStore
import com.jarvis.assistant.services.NotificationService
import com.jarvis.assistant.services.ScreenService
import org.json.JSONObject

/** Executa as ferramentas. As confirmações são exigidas aqui, independentemente do que a IA decidir. */
class ToolExecutor(
    context: Context,
    private val memory: MemoryStore,
    private val confirm: suspend (String) -> Boolean,
    private val changeVoice: () -> String,
) {
    private val apps = AppActions(context)
    private val device = DeviceActions(context)
    private val phone = PhoneActions(context)
    private val reminders = Reminders(context)
    private val weather = Weather()
    private val diagnostics = Diagnostics(context)

    /** Fica true após ler conteúdo de terceiros; a partir daí, saídas de dados também pedem confirmação. */
    var untrusted = false

    private val cancelled = "CANCELADO pelo usuário. Nada foi feito."

    private suspend fun guard(always: Boolean, description: String, action: suspend () -> String): String =
        if ((always || untrusted) && !confirm(description)) cancelled else action()

    suspend fun run(name: String, a: JSONObject): String = when (name) {
        "abrir_app" -> apps.open(a.getString("nome"))
        "abrir_url" -> a.getString("url").let { url -> guard(false, "Abrir o endereço $url?") { apps.openUrl(url) } }
        "pesquisar" -> a.getString("consulta").let { q -> guard(false, "Pesquisar por $q?") { apps.search(q, a.optString("onde", "web")) } }
        "abrir_configuracoes" -> apps.openSettings(a.optString("secao", "geral"))
        "volume" -> device.volume(a.getString("acao"), a.optInt("nivel", -1))
        "lanterna" -> device.torch(a.getBoolean("ligada"))
        "criar_alarme" -> apps.alarm(a.getInt("hora"), a.getInt("minuto"), a.optString("rotulo"))
        "criar_timer" -> apps.timer(a.getInt("segundos"), a.optString("rotulo"))
        "criar_lembrete" -> reminders.create(a.getString("texto"), a.getString("quando"))
        "listar_lembretes" -> reminders.describe()
        "cancelar_lembrete" -> reminders.cancel(a.getInt("id"))
        "buscar_contato" -> phone.describe(a.getString("nome"))
        "ligar" -> phone.resolve(a.getString("destino")).let { r ->
            r.contact?.let { c -> guard(true, "Ligar para ${c.name}, número ${c.number}?") { phone.call(c.number) } } ?: r.problem
        }
        "atender_chamada" -> phone.answer()
        "encerrar_chamada" -> phone.hangUp()
        "whatsapp_enviar" -> {
            val message = a.getString("mensagem")
            val r = phone.resolve(a.getString("destino"))
            r.contact?.let { c ->
                guard(true, "Enviar no WhatsApp para ${c.name}, ${c.number}: $message.") { apps.whatsApp(c.number, message) }
            } ?: r.problem
        }
        "ler_notificacoes" -> { untrusted = true; NotificationService.read(a.optString("app")) }
        "responder_notificacao" -> {
            val id = a.getInt("id")
            val message = a.getString("mensagem")
            val title = NotificationService.titleOf(id)
            if (title == null) "FALHA: essa notificação não permite resposta ou já sumiu."
            else guard(true, "Responder para $title: $message.") { NotificationService.reply(id, message) }
        }
        "ler_tela" -> { untrusted = true; ScreenService.use { it.describe() } }
        "tocar_na_tela" -> a.getString("texto").let { t -> guard(true, "Tocar em $t?") { ScreenService.use { it.tap(t) } } }
        "digitar" -> a.getString("texto").let { t -> guard(true, "Digitar: $t.") { ScreenService.use { it.type(t) } } }
        "navegar" -> ScreenService.use { it.navigate(a.getString("acao")) }
        "lembrar" -> {
            val key = a.getString("chave")
            val value = a.getString("valor")
            guard(false, "Guardar na memória: $key, $value?") { memory.put(key, value); "Anotado: $key: $value." }
        }
        "esquecer" -> if (memory.remove(a.getString("chave"))) "Apagado da memória." else "FALHA: não há esse item."
        "mostrar_painel" -> {
            UiState.panel = when (a.optString("tipo")) {
                "ajustes" -> Panel.SETTINGS
                "memoria" -> Panel.MEMORY
                "lembretes" -> Panel.REMINDERS
                "notificacoes" -> Panel.NOTIFICATIONS
                else -> Panel.NONE
            }
            apps.bringToFront()
        }
        "clima" -> weather.show(a.getString("cidade")).also { if (!it.startsWith("FALHA")) apps.bringToFront() }
        "diagnostico" -> { UiState.panel = Panel.DIAGNOSTICS; apps.bringToFront(); diagnostics.speak() }
        "trocar_voz" -> changeVoice()
        else -> "FALHA: ferramenta desconhecida."
    }
}
