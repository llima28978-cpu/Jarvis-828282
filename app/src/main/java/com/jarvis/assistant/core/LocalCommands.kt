package com.jarvis.assistant.core

/** Comandos simples que funcionam sem a IA (mais rápidos e sem custo). */
data class LocalCommand(val tool: String, val args: Map<String, Any>)

object LocalCommands {
    private val openApp = Regex("^(abra|abrir|abre) (o |a )?(.+)$")

    fun parse(heard: String): LocalCommand? {
        val t = TextRules.normalize(heard)
        return when {
            t.matches(Regex("(ligue|ligar|liga|acenda|acender|acende) (a )?lanterna")) -> cmd("lanterna", "ligada" to true)
            t.matches(Regex("(desligue|desligar|desliga|apague|apagar|apaga) (a )?lanterna")) -> cmd("lanterna", "ligada" to false)
            t.matches(Regex("(aumente|aumentar|aumenta) (o )?volume")) -> cmd("volume", "acao" to "aumentar")
            t.matches(Regex("(abaixe|abaixar|abaixa|diminua|diminuir|diminui) (o )?volume")) -> cmd("volume", "acao" to "diminuir")
            t.matches(Regex("(abra |abrir |abre )?(as )?configuracoes( do (celular|telefone))?")) -> cmd("abrir_configuracoes", "secao" to "geral")
            t.matches(Regex("(abra |abrir |mostre |mostrar )?(o )?painel( do jarvis)?|(abra |abrir )?(as )?configuracoes do jarvis")) -> cmd("mostrar_painel", "tipo" to "ajustes")
            t.matches(Regex("(abra |abrir |mostre |mostrar |faca |fazer )?(o |um )?diagnostico( do jarvis)?")) -> cmd("diagnostico")
            t.matches(Regex("(quanto de|qual a|qual o nivel da|como esta a) bateria( do (celular|telefone))?( eu tenho)?")) -> cmd("info_celular", "item" to "bateria")
            t.matches(Regex("(que horas sao|que horas e|qual a hora|que dia e hoje|qual a data|que data e hoje|qual o dia de hoje)")) -> cmd("info_celular", "item" to "hora")
            t.matches(Regex("(estou|to|tou) (no|com) (wifi|wi fi|internet)|tem internet|estou conectado")) -> cmd("info_celular", "item" to "rede")
            t.matches(Regex("(abra |abrir |mostre |mostrar )?(o )?historico( de acoes| do jarvis)?")) -> cmd("historico")
            t.matches(Regex("(troque|trocar|troca|mude|mudar|muda) (a |de )?voz")) -> cmd("trocar_voz")
            t.matches(Regex("(feche|fechar|fecha) (o )?painel")) -> cmd("mostrar_painel", "tipo" to "fechar")
            else -> openApp.find(t)?.groupValues?.get(3)
                // frases compostas ("abra o youtube e pesquise...") vão para a IA
                ?.takeIf { it.split(" ").size <= 3 && !it.contains(" e ") && !it.startsWith("configurac") }
                ?.let { cmd("abrir_app", "nome" to it) }
        }
    }

    private fun cmd(tool: String, vararg args: Pair<String, Any>) = LocalCommand(tool, mapOf(*args))
}
