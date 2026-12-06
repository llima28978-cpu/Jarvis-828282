package com.jarvis.assistant.services

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import com.jarvis.assistant.JarvisApp
import com.jarvis.assistant.MainActivity
import com.jarvis.assistant.R

/** Serviço em primeiro plano que mantém o microfone ativo. Só pode ser iniciado com o app visível. */
class JarvisService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        (application as JarvisApp).controller.shutdown()
        super.onDestroy()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val controller = (application as JarvisApp).controller
        if (intent == null || intent.action == STOP) {
            controller.shutdown()
            stopSelf()
            return START_NOT_STICKY
        }
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(CHANNEL, "Escuta do Jarvis", NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(this, 1, Intent(this, JarvisService::class.java).setAction(STOP), PendingIntent.FLAG_IMMUTABLE)
        val notification = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_jarvis)
            .setContentTitle("JARVIS ativo")
            .setContentText("Diga \"Ei, Jarvis\"")
            .setContentIntent(open)
            .addAction(Notification.Action.Builder(null, "Desligar", stop).build())
            .build()
        try {
            if (Build.VERSION.SDK_INT >= 30) startForeground(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
            else startForeground(1, notification)
            controller.start()
        } catch (e: Exception) {
            stopSelf()
        }
        return START_NOT_STICKY
    }

    companion object {
        private const val CHANNEL = "listening"
        private const val STOP = "com.jarvis.assistant.STOP"
        fun start(context: Context) =
            context.startForegroundService(Intent(context, JarvisService::class.java).setAction("start"))
    }
}
