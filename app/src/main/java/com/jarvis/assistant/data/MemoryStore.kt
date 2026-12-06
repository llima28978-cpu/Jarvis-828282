package com.jarvis.assistant.data

import android.content.Context
import org.json.JSONObject

/** Memória de preferências e correções, guardada só no aparelho. */
class MemoryStore(context: Context) {
    private val sp = context.getSharedPreferences("jarvis_memory", Context.MODE_PRIVATE)

    private fun load() = JSONObject(sp.getString("data", "{}") ?: "{}")
    private fun save(o: JSONObject) = sp.edit().putString("data", o.toString()).apply()

    fun put(key: String, value: String) = save(load().put(key.trim().lowercase(), value.trim()))

    fun remove(key: String): Boolean {
        val o = load()
        val found = o.remove(key.trim().lowercase()) != null
        save(o)
        return found
    }

    fun clear() = save(JSONObject())

    fun entries(): List<Pair<String, String>> {
        val o = load()
        return o.keys().asSequence().map { it to o.getString(it) }.toList()
    }

    fun asText() = entries().joinToString("\n") { "- ${it.first}: ${it.second}" }.ifBlank { "(vazia)" }
}
