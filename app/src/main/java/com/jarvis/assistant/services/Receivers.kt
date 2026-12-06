package com.jarvis.assistant.services

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.jarvis.assistant.R
import com.jarvis.assistant.actions.Reminders

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra("id", 0)
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("reminders", "Lembretes", NotificationManager.IMPORTANCE_HIGH))
        manager.notify(1000 + id, Notification.Builder(context, "reminders")
            .setSmallIcon(R.drawable.ic_jarvis)
            .setContentTitle("Lembrete do JARVIS")
            .setContentText(intent.getStringExtra("text"))
            .setAutoCancel(true)
            .build())
        Reminders(context).remove(id)
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            Reminders(context).rescheduleAll()
        }
    }
}
