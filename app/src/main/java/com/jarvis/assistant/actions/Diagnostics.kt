package com.jarvis.assistant.actions

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import android.speech.SpeechRecognizer
import com.jarvis.assistant.data.Prefs
import com.jarvis.assistant.services.NotificationService
import com.jarvis.assistant.services.ScreenService

/** Estado real de cada permissão e recurso, lido na hora. */
class Diagnostics(private val context: Context) {
    private fun granted(p: String) = context.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED

    fun report(): List<Pair<String, Boolean>> = listOf(
        "Chave da API salva" to Prefs(context).apiKey.isNotBlank(),
        "Microfone" to granted(Manifest.permission.RECORD_AUDIO),
        "Reconhecimento de voz instalado" to SpeechRecognizer.isRecognitionAvailable(context),
        "Contatos" to granted(Manifest.permission.READ_CONTACTS),
        "Ligações" to granted(Manifest.permission.CALL_PHONE),
        "Atender chamadas" to granted(Manifest.permission.ANSWER_PHONE_CALLS),
        "Notificações (leitura)" to (NotificationService.instance != null),
        "Acessibilidade (navegar em apps)" to (ScreenService.instance != null),
        "Sobrepor a outros apps" to Settings.canDrawOverlays(context),
    )

    fun speak(): String {
        val missing = report().filter { !it.second }.map { it.first }
        return if (missing.isEmpty()) "Tudo ativado."
        else "Faltam: ${missing.joinToString(", ")}. Abra os ajustes para ativar."
    }
}
