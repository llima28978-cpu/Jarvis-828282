package com.jarvis.assistant.actions

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class PhoneInfo(private val context: Context) {
    fun battery(): String {
        val i = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = i?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        if (level < 0 || scale <= 0) return "FALHA: não consegui ler a bateria."
        val status = i?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        return "Bateria em ${level * 100 / scale} por cento" + if (charging) ", carregando." else "."
    }

    fun network(): String {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return "Sem conexão com a internet."
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Conectado ao Wi-Fi."
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Usando dados móveis."
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Conectado por cabo."
            else -> "Conectado à internet."
        }
    }

    fun time(): String {
        val now = Date()
        val pt = Locale("pt", "BR")
        return "São ${SimpleDateFormat("H:mm", pt).format(now)} de ${SimpleDateFormat("EEEE, d 'de' MMMM 'de' yyyy", pt).format(now)}."
    }

    fun get(item: String): String = when (item) {
        "bateria" -> battery()
        "rede" -> network()
        "hora" -> time()
        else -> "${time()} ${battery()} ${network()}"
    }
}
