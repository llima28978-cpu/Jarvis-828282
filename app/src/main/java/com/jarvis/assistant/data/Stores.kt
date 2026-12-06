package com.jarvis.assistant.data

import android.content.Context
import com.jarvis.assistant.core.TextRules
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/** Listas (compras, tarefas...) guardadas só no aparelho. */
class ListStore(context: Context) {
    private val sp = context.getSharedPreferences("jarvis_lists", Context.MODE_PRIVATE)
    private fun load() = JSONObject(sp.getString("d", "{}") ?: "{}")
    private fun save(o: JSONObject) = sp.edit().putString("d", o.toString()).apply()
    private fun key(list: String) = TextRules.normalize(list).ifBlank { "compras" }

    fun add(list: String, item: String): String {
        val o = load()
        val arr = o.optJSONArray(key(list)) ?: JSONArray()
        arr.put(item.trim())
        o.put(key(list), arr)
        save(o)
        return "Adicionei $item à lista ${key(list)}. Agora são ${arr.length()} itens."
    }

    fun get(list: String): String {
        val arr = load().optJSONArray(key(list))
        if (arr == null || arr.length() == 0) return "A lista ${key(list)} está vazia."
        return "Lista ${key(list)}: " + (0 until arr.length()).joinToString("; ") { arr.getString(it) }
    }

    fun remove(list: String, item: String): String {
        val o = load()
        val arr = o.optJSONArray(key(list)) ?: return "FALHA: não há a lista ${key(list)}."
        val want = TextRules.normalize(item)
        val index = (0 until arr.length()).firstOrNull { TextRules.normalize(arr.getString(it)) == want }
            ?: (0 until arr.length()).firstOrNull { TextRules.normalize(arr.getString(it)).contains(want) }
            ?: return "FALHA: não encontrei $item na lista."
        val removed = arr.getString(index)
        arr.remove(index)
        save(o.put(key(list), arr))
        return "Removi $removed da lista."
    }
}

/** Registro simples de gastos. */
class ExpenseStore(context: Context) {
    private val sp = context.getSharedPreferences("jarvis_expenses", Context.MODE_PRIVATE)
    private fun load() = JSONArray(sp.getString("d", "[]") ?: "[]")

    fun add(value: Double, description: String): String {
        if (value <= 0) return "FALHA: o valor precisa ser maior que zero."
        val a = load()
        a.put(JSONObject().put("t", System.currentTimeMillis()).put("v", value).put("d", description.trim()))
        sp.edit().putString("d", a.toString()).apply()
        return "Registrei ${money(value)} em ${description.trim().ifBlank { "gastos" }}."
    }

    fun summary(period: String): String {
        val cal = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
        when (period) {
            "semana" -> cal.add(Calendar.DAY_OF_YEAR, -6)
            "mes" -> cal.set(Calendar.DAY_OF_MONTH, 1)
        }
        val from = cal.timeInMillis
        val a = load()
        var total = 0.0
        var count = 0
        val byDesc = mutableMapOf<String, Double>()
        for (i in 0 until a.length()) {
            val e = a.getJSONObject(i)
            if (e.getLong("t") < from) continue
            total += e.getDouble("v"); count++
            byDesc.merge(TextRules.normalize(e.optString("d")).ifBlank { "outros" }, e.getDouble("v"), Double::plus)
        }
        if (count == 0) return "Nenhum gasto registrado nesse período."
        val top = byDesc.entries.sortedByDescending { it.value }.take(3).joinToString(", ") { "${it.key} ${money(it.value)}" }
        return "$count gastos, total de ${money(total)}. Maiores: $top."
    }

    private fun money(v: Double) = "%.2f reais".format(Locale("pt", "BR"), v)
}

/** Registro das ações que o Jarvis executou. */
class ActionLog(context: Context) {
    private val sp = context.getSharedPreferences("jarvis_log", Context.MODE_PRIVATE)
    private fun load() = JSONArray(sp.getString("d", "[]") ?: "[]")

    fun add(tool: String, args: JSONObject, result: String) {
        val old = load()
        val out = JSONArray()
        for (i in maxOf(0, old.length() - 99) until old.length()) out.put(old.get(i))
        out.put(JSONObject().put("t", System.currentTimeMillis()).put("n", tool)
            .put("a", args.toString().take(100)).put("r", result.take(100)))
        sp.edit().putString("d", out.toString()).apply()
    }

    fun describe(): String {
        val a = load()
        if (a.length() == 0) return "Nenhuma ação registrada."
        val f = SimpleDateFormat("dd/MM HH:mm", Locale.US)
        return (a.length() - 1 downTo maxOf(0, a.length() - 30)).joinToString("\n") {
            val e = a.getJSONObject(it)
            "${f.format(e.getLong("t"))}  ${e.getString("n")}: ${e.getString("r")}"
        }
    }

    fun clear() = sp.edit().putString("d", "[]").apply()
}
