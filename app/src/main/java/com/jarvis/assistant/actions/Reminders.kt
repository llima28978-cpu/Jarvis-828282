package com.jarvis.assistant.actions

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.jarvis.assistant.services.ReminderReceiver
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class Reminder(val id: Int, val text: String, val time: Long)

/** Lembretes próprios (AlarmManager + notificação), persistidos para sobreviver à reinicialização. */
class Reminders(private val context: Context) {
    private val sp = context.getSharedPreferences("jarvis_reminders", Context.MODE_PRIVATE)
    private fun format() = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).apply { isLenient = false }

    fun all(): List<Reminder> {
        val a = JSONArray(sp.getString("list", "[]") ?: "[]")
        return (0 until a.length()).map { a.getJSONObject(it) }
            .map { Reminder(it.getInt("id"), it.getString("text"), it.getLong("time")) }
    }

    private fun save(list: List<Reminder>) {
        val a = JSONArray()
        list.forEach { a.put(JSONObject().put("id", it.id).put("text", it.text).put("time", it.time)) }
        sp.edit().putString("list", a.toString()).apply()
    }

    fun create(text: String, whenText: String): String {
        val time = runCatching { format().parse(whenText)!!.time }.getOrNull() ?: return "FALHA: data inválida."
        if (time <= System.currentTimeMillis()) return "FALHA: esse horário já passou."
        val r = Reminder((all().maxOfOrNull { it.id } ?: 0) + 1, text, time)
        save(all() + r)
        val exact = schedule(r)
        return "Lembrete ${r.id} agendado para $whenText." +
            if (exact) "" else " O Android pode atrasar alguns minutos, pois alarmes exatos estão desativados."
    }

    private fun pending(r: Reminder) = PendingIntent.getBroadcast(
        context, r.id,
        Intent(context, ReminderReceiver::class.java).putExtra("id", r.id).putExtra("text", r.text),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun schedule(r: Reminder): Boolean {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val exact = Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()
        if (exact) alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, r.time, pending(r))
        else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, r.time, pending(r))
        return exact
    }

    fun rescheduleAll() = all().forEach {
        // Os atrasados disparam em seguida.
        schedule(it)
    }

    fun cancel(id: Int): String {
        val r = all().firstOrNull { it.id == id } ?: return "FALHA: lembrete não encontrado."
        context.getSystemService(AlarmManager::class.java).cancel(pending(r))
        remove(id)
        return "Lembrete cancelado."
    }

    fun remove(id: Int) = save(all().filter { it.id != id })

    fun describe(): String = all().sortedBy { it.time }
        .joinToString("\n") { "${it.id}. ${format().format(Date(it.time))}: ${it.text}" }
        .ifBlank { "Nenhum lembrete agendado." }
}
