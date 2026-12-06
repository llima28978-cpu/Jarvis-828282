package com.jarvis.assistant

import android.app.Application
import android.content.Intent
import android.os.Process
import android.util.Log
import com.jarvis.assistant.core.JarvisController
import kotlin.system.exitProcess

class JarvisApp : Application() {
    val controller by lazy { JarvisController(this) }

    override fun onCreate() {
        super.onCreate()
        // Se o app cair, mostra o erro numa tela à parte em vez de só fechar.
        Thread.setDefaultUncaughtExceptionHandler { _, error ->
            try {
                startActivity(Intent(this, CrashActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                    .putExtra("trace", Log.getStackTraceString(error).take(6000)))
            } catch (_: Throwable) {
            }
            Process.killProcess(Process.myPid())
            exitProcess(10)
        }
    }

    companion object {
        /** True enquanto a tela do Jarvis está visível. */
        var visible = false
    }
}
