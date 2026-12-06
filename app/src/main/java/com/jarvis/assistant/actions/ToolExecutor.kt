package com.jarvis.assistant.actions

import android.content.Context
import com.jarvis.assistant.core.Panel
import com.jarvis.assistant.core.TextRules
import com.jarvis.assistant.core.UiState
import com.jarvis.assistant.data.ActionLog
import com.jarvis.assistant.data.ExpenseStore
import com.jarvis.assistant.data.ListStore
import com.jarvis.assistant.data.MemoryStore
import com.jarvis.assistant.data.Prefs
import com.jarvis.assistant.services.NotificationService
import com.jarvis.assistant.services.ScreenService
import org.json.JSONObject

/** Executa as ferramentas. As confirmações são exigidas aqui, independentemente do que a IA decidir. */
class ToolExecutor(
    context: Context,
    private val memory: MemoryStore,
    private val prefs: Prefs,
    private val confirm: suspend (String) -> Boolean,
    private val changeVoice: () -> String,
    private val needAuth: suspend () -> Boolean,
) {
    private val apps = AppActions(context)
    private val device = DeviceActions(context)
    private val phone = PhoneActions(context)
    private val reminders = Reminders(context)
    private val weather = Weather()
    private val diagnostics = Diagnostics(context)
    private val web = WebActions(prefs)
    private val info = PhoneInfo(context)
    private val lists = ListStore(context)
    private val expenses = ExpenseStore(context)
    private val log = ActionLog(context)
    private val calendar = CalendarActions(context, apps)
    private val music = MusicActions(context, apps)
    private val notes = NotesActions(context, prefs)
    private val vision = VisionActions(context, prefs)
    private val updates = UpdateActions(context, apps)

    /** Fica true após ler conteúdo de terceiros; a partir daí, saídas de dados também pedem confirmação. */
    var untrusted = false

    private val cancelled = "CANCELADO pelo usuário. Nada foi feito."
    private val noAuth = "CANCELADO: a autenticação não foi concluída. O JARVIS precisa estar aberto na tela."

    /** No modo convidado, nada que mexa em dados pessoais ou envie algo em seu nome. */
    private val guestBlocked = setOf(
        "ligar", "atender_chamada", "encerrar_chamada", "whatsapp_enviar", "ler_notificacoes", "responder_notificacao",
        "ler_tela", "tocar_na_tela", "digitar", "buscar_contato", "lembrar", "esquecer", "lista_ver", "gastos_resumo",
        "historico", "agenda_consultar", "agenda_criar", "nota_anotar", "nota_criar", "nota_buscar", "olhar_camera",
        "resumo_do_dia", "listar_lembretes",
    )

    private suspend fun guard(always: Boolean, description: String, action: suspend () -> String): String {
        if ((always || untrusted) && !confirm(description)) return cancelled
        if (always && prefs.lock && !needAuth()) return noAuth
        return action()
    }

    private suspend fun locked(): Boolean = prefs.lock && !needAuth()

    suspend fun run(name: String, a: JSONObject): String {
        val result = if (prefs.guest && name in guestBlocked) "FALHA: o modo convidado está ativo." else dispatch(name, a)
        if (name != "historico" && name != "mostrar_painel") log.add(name, a, result)
        return result
    }

    private fun onOff(value: String): Boolean? = when (TextRules.normalize(value)) {
        "ligado", "ligar", "ativado", "ativar", "sim", "on", "true", "ligue" -> true
        "desligado", "desligar", "desativado", "desativar", "nao", "off", "false", "desligue" -> false
        else -> null
    }

    private suspend fun configure(option: String, value: String): String {
        if (option == "personalidade") {
            val p = TextRules.normalize(value)
            if (p !in setOf("padrao", "formal", "descontraido", "curto")) return "FALHA: as opções são padrão, formal, descontraído ou curto."
            prefs.persona = p
            return "Personalidade ajustada."
        }
        val on = onOff(value) ?: return "FALHA: diga ligado ou desligado."
        return when (option) {
            "conversa_continua" -> { prefs.continuous = on; if (on) "Modo conversa ligado. Diga obrigado para encerrar." else "Modo conversa desligado." }
            "voz_natural" -> { prefs.naturalVoice = on; if (on) "Voz natural ligada." else "Voz natural desligada." }
            "trava_biometrica" ->
                if (on) { if (!needAuth()) noAuth else { prefs.lock = true; "Trava ligada. Ligações, mensagens e leituras pedirão seu desbloqueio." } }
                else if (!needAuth()) noAuth else { prefs.lock = false; "Trava desligada." }
            "modo_convidado" ->
                if (on) { prefs.guest = true; "Modo convidado ligado." }
                else if (!needAuth()) noAuth else { prefs.guest = false; "Modo convidado desligado." }
            else -> "FALHA: ajuste desconhecido."
        }
    }

    private suspend fun summary(city: String): String {
        val parts = mutableListOf(info.time(), info.battery())
        if (city.isNotBlank()) parts.add(weather.load(city).second)
        parts.add("Agenda de hoje: " + calendar.upcoming(1))
        parts.add("Lembretes: " + reminders.describe())
        parts.add(if (NotificationService.instance != null) "Notificações pendentes: ${NotificationService.list().size}." else "Acesso a notificações desligado.")
        untrusted = true
        return parts.joinToString("\n")
    }

    private suspend fun dispatch(name: String, a: JSONObject): String = when (name) {
        "abrir_app" -> apps.open(a.getString("nome"))
        "abrir_url" -> a.getString("url").let { url -> guard(false, "Abrir o endereço $url?") { apps.openUrl(url) } }
        "pesquisar" -> a.getString("consulta").let { q -> guard(false, "Pesquisar por $q?") { apps.search(q, a.optString("onde", "web")) } }
        "buscar_na_web" -> a.getString("consulta").let { q ->
            guard(false, "Pesquisar na web: $q?") { web.search(q).also { untrusted = true } }
        }
        "ler_pagina" -> a.getString("url").let { url ->
            guard(false, "Ler a página $url?") { web.readPage(url).also { untrusted = true } }
        }
        "info_celular" -> info.get(a.optString("item", "tudo"))
        "abrir_camera" -> apps.camera(a.optBoolean("selfie", false))
        "lista_adicionar" -> lists.add(a.getString("lista"), a.getString("item"))
        "lista_ver" -> lists.get(a.getString("lista"))
        "lista_remover" -> lists.remove(a.getString("lista"), a.getString("item"))
        "gasto_registrar" -> expenses.add(a.getDouble("valor"), a.optString("descricao"))
        "gastos_resumo" -> expenses.summary(a.optString("periodo", "mes"))
        "historico" -> { UiState.panel = Panel.HISTORY; apps.bringToFront(); log.describe().lines().take(5).joinToString("\n") }
        "agenda_consultar" -> calendar.upcoming(a.optInt("dias", 1)).also { untrusted = true }
        "agenda_criar" -> calendar.create(a.getString("titulo"), a.getString("inicio"), a.optString("fim"), a.optString("local"))
        "musica" -> music.control(a.getString("acao"))
        "tocar_musica" -> music.play(a.getString("busca"))
        "nota_anotar" -> a.getString("texto").let { t ->
            guard(false, "Anotar no Obsidian: $t?") { notes.append(t, a.optString("nota")) }
        }
        "nota_criar" -> a.getString("titulo").let { title ->
            guard(false, "Criar a nota $title no Obsidian?") { notes.create(title, a.getString("texto")) }
        }
        "nota_buscar" -> notes.search(a.getString("termo")).also { untrusted = true }
        "resumo_do_dia" -> summary(a.optString("cidade"))
        "olhar_camera" -> a.getString("pergunta").let { q ->
            guard(true, "Tirar uma foto e enviar ao Gemini para analisar?") { vision.look(q).also { untrusted = true } }
        }
        "verificar_atualizacao" -> updates.check()
        "configurar" -> configure(a.getString("opcao"), a.getString("valor"))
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
        "ler_notificacoes" -> if (locked()) noAuth else { untrusted = true; NotificationService.read(a.optString("app")) }
        "responder_notificacao" -> {
            val id = a.getInt("id")
            val message = a.getString("mensagem")
            val title = NotificationService.titleOf(id)
            if (title == null) "FALHA: essa notificação não permite resposta ou já sumiu."
            else guard(true, "Responder para $title: $message.") { NotificationService.reply(id, message) }
        }
        "ler_tela" -> if (locked()) noAuth else { untrusted = true; ScreenService.use { it.describe() } }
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
