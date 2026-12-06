package com.jarvis.assistant.actions

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import com.jarvis.assistant.JarvisApp
import com.jarvis.assistant.MainActivity
import com.jarvis.assistant.core.TextRules
import com.jarvis.assistant.services.ScreenService
import kotlinx.coroutines.delay

class AppActions(private val context: Context) {

    /** O Android bloqueia, sem avisar, a abertura de telas em segundo plano sem a permissão de sobreposição. */
    fun launch(intent: Intent, success: String): String {
        if (!JarvisApp.visible && !Settings.canDrawOverlays(context)) {
            return "FALHA: com o Jarvis em segundo plano, é preciso ativar a permissão Sobrepor a outros apps."
        }
        return try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            success
        } catch (e: Exception) {
            "FALHA: nenhum aplicativo conseguiu executar essa ação."
        }
    }

    fun camera(selfie: Boolean): String {
        val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
        if (selfie) {
            intent.putExtra("android.intent.extras.CAMERA_FACING", 1)
            intent.putExtra("android.intent.extra.USE_FRONT_CAMERA", true)
        }
        return launch(intent, if (selfie) "Abrindo a câmera frontal." else "Abrindo a câmera.")
    }

    fun bringToFront(): String =
        launch(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT), "Pronto.")

    fun open(name: String): String {
        val pm = context.packageManager
        val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val installed = pm.queryIntentActivities(query, 0)
            .map { it.loadLabel(pm).toString() to it.activityInfo.packageName }
        val match = TextRules.bestMatches(name, installed) { it.first }.minByOrNull { it.first.length }
        val wanted = TextRules.normalize(name)
        if (match == null) {
            if (wanted == "navegador") return openUrl("https://www.google.com")
            return "FALHA: não encontrei um aplicativo chamado $name."
        }
        val intent = pm.getLaunchIntentForPackage(match.second) ?: return "FALHA: ${match.first} não pode ser aberto."
        return launch(intent, "Abrindo ${match.first}.")
    }

    fun openUrl(url: String): String {
        val uri = Uri.parse(url)
        if (uri.scheme != "https" && uri.scheme != "http") return "FALHA: só abro endereços http ou https."
        return launch(Intent(Intent.ACTION_VIEW, uri), "Abrindo o endereço.")
    }

    fun search(query: String, where: String): String {
        val base = if (where == "youtube") "https://www.youtube.com/results?search_query=" else "https://www.google.com/search?q="
        return openUrl(base + Uri.encode(query))
    }

    fun openSettings(section: String): String {
        val action = when (section) {
            "wifi" -> Settings.ACTION_WIFI_SETTINGS
            "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS
            "tela" -> Settings.ACTION_DISPLAY_SETTINGS
            "som" -> Settings.ACTION_SOUND_SETTINGS
            "bateria" -> Intent.ACTION_POWER_USAGE_SUMMARY
            "aplicativos" -> Settings.ACTION_APPLICATION_SETTINGS
            "localizacao" -> Settings.ACTION_LOCATION_SOURCE_SETTINGS
            else -> Settings.ACTION_SETTINGS
        }
        return launch(Intent(action), "Abrindo as configurações.")
    }

    fun alarm(hour: Int, minute: Int, label: String): String {
        if (hour !in 0..23 || minute !in 0..59) return "FALHA: horário inválido."
        return launch(Intent(AlarmClock.ACTION_SET_ALARM)
            .putExtra(AlarmClock.EXTRA_HOUR, hour)
            .putExtra(AlarmClock.EXTRA_MINUTES, minute)
            .putExtra(AlarmClock.EXTRA_MESSAGE, label)
            .putExtra(AlarmClock.EXTRA_SKIP_UI, true),
            "Pedido de alarme para %02d:%02d enviado ao relógio.".format(hour, minute))
    }

    fun timer(seconds: Int, label: String): String {
        if (seconds !in 1..86400) return "FALHA: duração inválida."
        return launch(Intent(AlarmClock.ACTION_SET_TIMER)
            .putExtra(AlarmClock.EXTRA_LENGTH, seconds)
            .putExtra(AlarmClock.EXTRA_MESSAGE, label)
            .putExtra(AlarmClock.EXTRA_SKIP_UI, true),
            "Pedido de timer enviado ao relógio.")
    }

    /** Abre a conversa com o texto pronto. O envio automático depende do serviço de acessibilidade. */
    suspend fun whatsApp(number: String, message: String): String {
        val digits = TextRules.whatsAppNumber(number) ?: return "FALHA: número inválido. Inclua o DDD."
        val pm = context.packageManager
        val pkg = listOf("com.whatsapp", "com.whatsapp.w4b").firstOrNull { pm.getLaunchIntentForPackage(it) != null }
            ?: return "FALHA: o WhatsApp não está instalado."
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$digits?text=${Uri.encode(message)}")).setPackage(pkg)
        val opened = launch(intent, "ok")
        if (opened != "ok") return opened
        val manual = "Mensagem preparada no WhatsApp, mas NÃO enviada. O usuário precisa tocar em enviar."
        val service = ScreenService.instance ?: return manual
        repeat(16) {
            delay(500)
            if (service.sendWhatsApp(pkg, message)) return "Toquei no botão de enviar do WhatsApp."
        }
        return manual
    }
}
