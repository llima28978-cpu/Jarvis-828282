package com.jarvis.assistant.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Cliente mínimo da API Gemini (generateContent, REST). A chave vai no cabeçalho, nunca na URL. */
class GeminiClient {
    suspend fun send(apiKey: String, model: String, system: String, tools: JSONArray, contents: JSONArray): JSONObject {
        val body = JSONObject()
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system))))
            .put("contents", contents)
            .put("tools", JSONArray().put(JSONObject().put("functionDeclarations", tools)))
            .put("toolConfig", JSONObject().put("functionCallingConfig", JSONObject().put("mode", "AUTO")))
        val payload = body.toString().toByteArray()
        val name = model.removePrefix("models/").trim()

        return withContext(Dispatchers.IO) {
            val c = URL("https://generativelanguage.googleapis.com/v1beta/models/$name:generateContent")
                .openConnection() as HttpURLConnection
            try {
                c.requestMethod = "POST"
                c.connectTimeout = 15_000
                c.readTimeout = 90_000
                c.doOutput = true
                c.setRequestProperty("content-type", "application/json")
                c.setRequestProperty("x-goog-api-key", apiKey)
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
            400 -> if (detail.contains("API key", ignoreCase = true)) "a chave da API é inválida." else "pedido recusado. $detail"
            403 -> "a chave da API não tem permissão. Confira se é do Google AI Studio."
            404 -> "modelo não encontrado. Confira o nome nos ajustes."
            429 -> "limite de uso do Gemini atingido. Tente de novo em instantes."
            500, 503 -> "o serviço do Gemini está instável. Tente de novo."
            else -> "erro $code da API. $detail"
        }
    }
}
