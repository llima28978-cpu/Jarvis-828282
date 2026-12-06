package com.jarvis.assistant.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Cliente mínimo da Messages API da Anthropic (https://platform.claude.com/docs). */
class ClaudeClient {
    suspend fun send(apiKey: String, model: String, system: String, tools: JSONArray, messages: JSONArray): JSONObject {
        val body = JSONObject()
            .put("model", model)
            .put("max_tokens", 8000)
            .put("system", system)
            .put("tools", tools)
            .put("messages", messages)
        // Esforço baixo reduz a latência da conversa por voz. Modelos Haiku antigos não aceitam o campo.
        if (!model.contains("haiku")) body.put("output_config", JSONObject().put("effort", "low"))
        val payload = body.toString().toByteArray()

        return withContext(Dispatchers.IO) {
            val c = URL("https://api.anthropic.com/v1/messages").openConnection() as HttpURLConnection
            try {
                c.requestMethod = "POST"
                c.connectTimeout = 15_000
                c.readTimeout = 90_000
                c.doOutput = true
                c.setRequestProperty("content-type", "application/json")
                c.setRequestProperty("x-api-key", apiKey)
                c.setRequestProperty("anthropic-version", "2023-06-01")
                c.outputStream.use { it.write(payload) }
                val code = c.responseCode
                val text = (if (code in 200..299) c.inputStream else c.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (code !in 200..299) throw IllegalStateException(describeError(code, text))
                JSONObject(text)
            } finally {
                c.disconnect()
            }
        }
    }

    private fun describeError(code: Int, body: String): String {
        val detail = runCatching { JSONObject(body).getJSONObject("error").getString("message") }.getOrDefault("")
        return when (code) {
            401 -> "a chave da API foi recusada."
            404 -> "modelo não encontrado. Confira o nome nos ajustes."
            429 -> "limite de uso da API atingido. Tente de novo em instantes."
            529 -> "o serviço de IA está sobrecarregado."
            else -> "erro $code da API. $detail"
        }
    }
}
