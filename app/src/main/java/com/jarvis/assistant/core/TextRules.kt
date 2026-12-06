package com.jarvis.assistant.core

import java.text.Normalizer

/** Funções puras de texto (sem dependência do Android, testáveis na JVM). */
object TextRules {
    private val accents = Regex("\\p{Mn}+")
    private val punctuation = Regex("[^a-z0-9 ]")
    private val spaces = Regex("\\s+")

    fun normalize(s: String): String =
        Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
            .replace(accents, "")
            .replace(punctuation, " ")
            .replace(spaces, " ")
            .trim()

    private val wake = Regex("\\b(ei|hey|ey|e|oi|ok|ai|hei|eh|ae) (jarvis|jarves|jarvi|javis|jarbas|jarviz|garvis|charves|gervais|jarvas|javes|jarvez|jarbis|jarvy|jarvus)\\b")

    /** Retorna o comando dito após "Ei, Jarvis" (pode ser vazio) ou null se não houve ativação. */
    fun afterWakeWord(heard: String): String? {
        val words = heard.trim().split(spaces)
        for (i in words.indices) {
            val two = normalize(words.drop(i).take(2).joinToString(" "))
            if (wake.matches(two)) return words.drop(i + 2).joinToString(" ").trim()
            // O modelo offline pode separar "jarvis" em duas palavras ("já vis").
            if (i + 2 < words.size && wake.matches(normalize(words[i] + " " + words[i + 1] + words[i + 2]))) {
                return words.drop(i + 3).joinToString(" ").trim()
            }
        }
        return null
    }

    private val endPhrases = setOf("obrigado", "obrigado jarvis", "valeu", "valeu jarvis", "tchau", "tchau jarvis",
        "encerrar", "pode encerrar", "isso e tudo", "so isso", "era so isso")

    fun endsConversation(heard: String) = normalize(heard) in endPhrases

    private val stopPhrases = setOf("pare", "para", "pare jarvis", "para jarvis", "jarvis pare", "jarvis para",
        "ei jarvis pare", "ei jarvis para", "silencio", "chega", "pode parar")

    fun isStop(heard: String) = normalize(heard) in stopPhrases

    /** Enquanto o Jarvis fala há eco, então basta a palavra "pare" aparecer, desde que ele não a esteja dizendo. */
    fun interruptsSpeech(heard: String, speaking: String): Boolean {
        val said = normalize(speaking).split(" ").toSet()
        return normalize(heard).split(" ").any { (it == "pare" || it == "silencio") && it !in said }
    }

    private val yes = setOf("sim", "confirmar", "confirma", "confirmo", "confirmado", "pode", "pode sim",
        "sim pode", "pode enviar", "sim confirmar", "pode ligar", "autorizo")
    private val no = setOf("nao", "cancelar", "cancela", "cancele", "negativo", "nao envie", "nao ligue",
        "nao pode", "deixa", "deixa pra la") + stopPhrases

    /** true = confirmou, false = recusou, null = não entendi. Exige a frase inteira. */
    fun confirmation(heard: String): Boolean? = when (normalize(heard)) {
        in yes -> true
        in no -> false
        else -> null
    }

    /** Número no formato aceito pelo wa.me (somente dígitos, com código do país; assume Brasil). */
    fun whatsAppNumber(raw: String): String? {
        val plus = raw.trim().startsWith("+")
        var digits = raw.filter { it.isDigit() }
        if (!plus) {
            digits = digits.trimStart('0')
            if (digits.length == 10 || digits.length == 11) digits = "55$digits"
        }
        return digits.takeIf { it.length in 11..15 }
    }

    /** Escolhe o melhor nome de uma lista: igual > começa com > contém. */
    fun <T> bestMatches(query: String, items: List<T>, name: (T) -> String): List<T> {
        val q = normalize(query)
        if (q.isEmpty()) return emptyList()
        val exact = items.filter { normalize(name(it)) == q }
        if (exact.isNotEmpty()) return exact
        val prefix = items.filter { normalize(name(it)).startsWith("$q ") }
        if (prefix.isNotEmpty()) return prefix
        return items.filter { normalize(name(it)).contains(q) }
    }
}
