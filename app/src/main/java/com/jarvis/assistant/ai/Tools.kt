package com.jarvis.assistant.ai

import org.json.JSONArray
import org.json.JSONObject

/** Declaração das ferramentas oferecidas à IA. A execução está em actions/ToolExecutor. */
object Tools {
    private class P(val name: String, val type: String, val desc: String, val required: Boolean = true, val options: List<String>? = null)

    private fun s(name: String, desc: String, required: Boolean = true) = P(name, "string", desc, required)
    private fun i(name: String, desc: String, required: Boolean = true) = P(name, "integer", desc, required)
    private fun n(name: String, desc: String, required: Boolean = true) = P(name, "number", desc, required)
    private fun b(name: String, desc: String, required: Boolean = true) = P(name, "boolean", desc, required)
    private fun e(name: String, vararg options: String) = P(name, "string", name, true, options.toList())

    private fun tool(name: String, desc: String, vararg params: P): JSONObject {
        val props = JSONObject()
        val required = JSONArray()
        params.forEach { p ->
            val o = JSONObject().put("type", p.type.uppercase()).put("description", p.desc)
            p.options?.let { o.put("enum", JSONArray(it)) }
            props.put(p.name, o)
            if (p.required) required.put(p.name)
        }
        val schema = JSONObject().put("name", name).put("description", desc)
        // Ferramentas sem parâmetros não podem declarar um objeto vazio.
        if (params.isNotEmpty()) schema.put("parameters",
            JSONObject().put("type", "OBJECT").put("properties", props).put("required", required))
        return schema
    }

    fun definitions(): JSONArray = JSONArray(listOf(
        tool("abrir_app", "Abre um aplicativo instalado pelo nome.", s("nome", "Nome do app")),
        tool("abrir_url", "Abre um endereço no navegador.", s("url", "URL começando com https://")),
        tool("pesquisar", "Pesquisa na web ou no YouTube.", s("consulta", "Termos"), e("onde", "web", "youtube")),
        tool("abrir_configuracoes", "Abre uma tela de configurações do Android.",
            e("secao", "geral", "wifi", "bluetooth", "tela", "som", "bateria", "aplicativos", "localizacao")),
        tool("volume", "Controla o volume de mídia.", e("acao", "aumentar", "diminuir", "definir", "mudo"),
            i("nivel", "0 a 100, só para definir", false)),
        tool("lanterna", "Liga ou desliga a lanterna.", P("ligada", "boolean", "true liga")),
        tool("criar_alarme", "Cria um alarme no app de relógio.", i("hora", "0-23"), i("minuto", "0-59"), s("rotulo", "Nome", false)),
        tool("criar_timer", "Inicia um timer no app de relógio.", i("segundos", "Duração"), s("rotulo", "Nome", false)),
        tool("criar_lembrete", "Agenda uma notificação de lembrete.", s("texto", "O que lembrar"),
            s("quando", "Data e hora local no formato yyyy-MM-dd HH:mm")),
        tool("listar_lembretes", "Lista os lembretes agendados."),
        tool("cancelar_lembrete", "Cancela um lembrete.", i("id", "Id vindo de listar_lembretes")),
        tool("buscar_contato", "Procura contatos na agenda.", s("nome", "Nome")),
        tool("ligar", "Faz uma ligação telefônica (pede confirmação).", s("destino", "Nome do contato ou número")),
        tool("atender_chamada", "Atende a chamada telefônica que está tocando."),
        tool("encerrar_chamada", "Encerra ou recusa a chamada telefônica."),
        tool("whatsapp_enviar", "Prepara e envia mensagem no WhatsApp (pede confirmação).",
            s("destino", "Nome do contato ou número"), s("mensagem", "Texto exato")),
        tool("ler_notificacoes", "Lê notificações recentes, inclusive mensagens novas do WhatsApp.", s("app", "Filtrar por app", false)),
        tool("responder_notificacao", "Responde a uma mensagem pela própria notificação (pede confirmação).",
            i("id", "Id vindo de ler_notificacoes"), s("mensagem", "Texto exato")),
        tool("ler_tela", "Lê os textos e botões visíveis no app aberto."),
        tool("tocar_na_tela", "Toca em um item visível pelo texto dele (pede confirmação).", s("texto", "Texto do item")),
        tool("digitar", "Digita no campo de texto focado (pede confirmação).", s("texto", "Texto")),
        tool("navegar", "Navega no aparelho.", e("acao", "voltar", "inicio", "recentes", "rolar_baixo", "rolar_cima")),
        tool("lembrar", "Salva uma preferência, fato ou correção do usuário.", s("chave", "Assunto curto"), s("valor", "O que guardar")),
        tool("esquecer", "Apaga um item da memória.", s("chave", "Assunto")),
        tool("mostrar_painel", "Mostra ou fecha um painel na tela do Jarvis.",
            e("tipo", "ajustes", "memoria", "lembretes", "notificacoes", "fechar")),
        tool("buscar_na_web", "Pesquisa na internet informações atuais: notícias, cotações, placares, fatos recentes, qualquer assunto.", s("consulta", "O que pesquisar")),
        tool("ler_pagina", "Lê o texto de uma página da web pública para responder ou resumir.", s("url", "Endereço https://")),
        tool("info_celular", "Informa bateria, conexão, hora e data do aparelho.", e("item", "bateria", "rede", "hora", "tudo")),
        tool("abrir_camera", "Abre o app da câmera.", b("selfie", "true para a câmera frontal", false)),
        tool("lista_adicionar", "Adiciona um item a uma lista (compras, tarefas etc).", s("lista", "Nome da lista"), s("item", "Item")),
        tool("lista_ver", "Lê os itens de uma lista.", s("lista", "Nome da lista")),
        tool("lista_remover", "Remove um item de uma lista.", s("lista", "Nome da lista"), s("item", "Item")),
        tool("gasto_registrar", "Registra um gasto em reais.", n("valor", "Valor em reais"), s("descricao", "Com o que foi")),
        tool("gastos_resumo", "Resume os gastos registrados.", e("periodo", "hoje", "semana", "mes")),
        tool("historico", "Mostra a lista das ações que o Jarvis executou."),
        tool("configurar", "Muda um ajuste do Jarvis.", e("opcao", "conversa_continua", "voz_natural", "trava_biometrica", "modo_convidado", "personalidade"),
            s("valor", "ligado, desligado; ou, para personalidade: padrao, formal, descontraido, curto")),
        tool("agenda_consultar", "Lista os compromissos do calendário dos próximos dias.", i("dias", "Quantos dias à frente, de 1 a 30", false)),
        tool("agenda_criar", "Abre o calendário com um compromisso preenchido (o usuário toca em salvar).", s("titulo", "Título"),
            s("inicio", "Início, formato yyyy-MM-dd HH:mm"), s("fim", "Fim, formato yyyy-MM-dd HH:mm", false), s("local", "Local", false)),
        tool("musica", "Controla a música ou o vídeo que está tocando.", e("acao", "tocar", "pausar", "proxima", "anterior")),
        tool("tocar_musica", "Pede ao app de música para tocar uma música, artista ou playlist.", s("busca", "O que tocar")),
        tool("nota_anotar", "Acrescenta uma linha numa nota do Obsidian (por padrão, a nota do dia).", s("texto", "O que anotar"), s("nota", "Nome da nota", false)),
        tool("nota_criar", "Cria uma nota nova no Obsidian.", s("titulo", "Título"), s("texto", "Conteúdo")),
        tool("nota_buscar", "Procura um termo nas notas do Obsidian.", s("termo", "O que procurar")),
        tool("resumo_do_dia", "Reúne hora, bateria, clima, agenda, lembretes e notificações para o resumo do dia.", s("cidade", "Cidade para o clima", false)),
        tool("olhar_camera", "Tira uma foto com a câmera e responde uma pergunta sobre o que ela mostra (ler texto, traduzir, descrever).", s("pergunta", "O que perguntar sobre a imagem")),
        tool("verificar_atualizacao", "Verifica se há uma versão mais nova do Jarvis no GitHub."),
        tool("clima", "Mostra e informa o clima atual e a previsão de hoje de uma cidade, com mapa de vento na tela.", s("cidade", "Nome da cidade")),
        tool("diagnostico", "Verifica quais permissões e recursos do Jarvis estão ativados e mostra a tela de diagnóstico."),
        tool("trocar_voz", "Troca para a próxima voz em português instalada."),
    ))
}
