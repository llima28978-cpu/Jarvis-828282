package com.jarvis.assistant.actions

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.Settings
import android.telecom.TelecomManager
import com.jarvis.assistant.JarvisApp
import com.jarvis.assistant.core.TextRules

data class Contact(val name: String, val number: String)
data class Resolution(val contact: Contact?, val problem: String)

@SuppressLint("MissingPermission")
class PhoneActions(private val context: Context) {
    private fun granted(p: String) = context.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED

    private fun search(name: String): List<Contact> {
        val all = mutableListOf<Contact>()
        context.contentResolver.query(Phone.CONTENT_URI, arrayOf(Phone.DISPLAY_NAME, Phone.NUMBER), null, null, null)?.use {
            while (it.moveToNext()) {
                val n = it.getString(0) ?: continue
                val number = it.getString(1) ?: continue
                all.add(Contact(n, number))
            }
        }
        return TextRules.bestMatches(name, all) { it.name }
            .distinctBy { it.name + it.number.filter(Char::isDigit).takeLast(8) }
    }

    private fun list(found: List<Contact>) = found.take(6).joinToString("; ") { "${it.name}: ${it.number}" }

    fun describe(name: String): String {
        if (!granted(Manifest.permission.READ_CONTACTS)) return "FALHA: permissão de contatos não concedida."
        val found = search(name)
        return if (found.isEmpty()) "Nenhum contato encontrado para $name." else list(found)
    }

    fun resolve(target: String): Resolution {
        if (target.matches(Regex("[+0-9 ()\\-]{3,20}"))) return Resolution(Contact("número informado", target), "")
        if (!granted(Manifest.permission.READ_CONTACTS)) return Resolution(null, "FALHA: permissão de contatos não concedida.")
        val found = search(target)
        return when (found.size) {
            0 -> Resolution(null, "FALHA: não encontrei $target nos contatos.")
            1 -> Resolution(found[0], "")
            else -> Resolution(null, "Há mais de uma opção, pergunte qual e use o número: ${list(found)}")
        }
    }

    fun call(number: String): String {
        if (!granted(Manifest.permission.CALL_PHONE)) return "FALHA: permissão de ligação não concedida."
        if (!JarvisApp.visible && !Settings.canDrawOverlays(context)) {
            return "FALHA: em segundo plano é preciso a permissão Sobrepor a outros apps."
        }
        return try {
            context.startActivity(Intent(Intent.ACTION_CALL, Uri.fromParts("tel", number, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            "Ligação iniciada."
        } catch (e: Exception) {
            "FALHA: não foi possível iniciar a ligação."
        }
    }

    @Suppress("DEPRECATION")
    fun answer(): String {
        if (!granted(Manifest.permission.ANSWER_PHONE_CALLS)) return "FALHA: permissão para atender não concedida."
        // O Android não informa se a chamada foi de fato atendida.
        context.getSystemService(TelecomManager::class.java).acceptRingingCall()
        return "Enviei o comando para atender. Só funciona se havia uma chamada telefônica tocando."
    }

    @Suppress("DEPRECATION")
    fun hangUp(): String {
        if (!granted(Manifest.permission.ANSWER_PHONE_CALLS)) return "FALHA: permissão de chamadas não concedida."
        if (Build.VERSION.SDK_INT < 28) return "FALHA: encerrar chamadas exige Android 9 ou superior."
        return if (context.getSystemService(TelecomManager::class.java).endCall()) "Chamada encerrada."
        else "FALHA: não há chamada para encerrar."
    }
}
