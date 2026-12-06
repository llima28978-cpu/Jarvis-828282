package com.jarvis.assistant.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Preferências do app. A chave da API é cifrada com uma chave do Android Keystore. */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("jarvis", Context.MODE_PRIVATE)

    var model: String
        get() = sp.getString("model", null)?.ifBlank { null } ?: "gemini-3.8-flash"
        set(v) = sp.edit().putString("model", v.trim()).apply()

    var voice: String
        get() = sp.getString("voice", "") ?: ""
        set(v) = sp.edit().putString("voice", v).apply()

    var naturalVoice: Boolean
        get() = sp.getBoolean("natural", true)
        set(v) = sp.edit().putBoolean("natural", v).apply()

    var geminiVoice: String
        get() = sp.getString("gvoice", "Charon") ?: "Charon"
        set(v) = sp.edit().putString("gvoice", v).apply()

    var offlineWake: Boolean
        get() = sp.getBoolean("offline_wake", false)
        set(v) = sp.edit().putBoolean("offline_wake", v).apply()

    var persona: String
        get() = sp.getString("persona", "padrao") ?: "padrao"
        set(v) = sp.edit().putString("persona", v).apply()

    var continuous: Boolean
        get() = sp.getBoolean("continuous", false)
        set(v) = sp.edit().putBoolean("continuous", v).apply()

    /** Exige digital, rosto ou PIN antes de ações sensíveis. */
    var lock: Boolean
        get() = sp.getBoolean("lock", false)
        set(v) = sp.edit().putBoolean("lock", v).apply()

    /** No modo convidado, as ações que mexem em dados pessoais ficam bloqueadas. */
    var guest: Boolean
        get() = sp.getBoolean("guest", false)
        set(v) = sp.edit().putBoolean("guest", v).apply()

    var vaultUri: String
        get() = sp.getString("vault", "") ?: ""
        set(v) = sp.edit().putString("vault", v).apply()

    var apiKey: String
        get() = runCatching {
            val data = Base64.decode(sp.getString("key", "") ?: "", Base64.NO_WRAP)
            if (data.size <= 12) return@runCatching ""
            val c = Cipher.getInstance(TRANSFORM)
            c.init(Cipher.DECRYPT_MODE, secret(), GCMParameterSpec(128, data, 0, 12))
            String(c.doFinal(data, 12, data.size - 12))
        }.getOrDefault("")
        set(v) {
            val c = Cipher.getInstance(TRANSFORM)
            c.init(Cipher.ENCRYPT_MODE, secret())
            val data = c.iv + c.doFinal(v.trim().toByteArray())
            sp.edit().putString("key", Base64.encodeToString(data, Base64.NO_WRAP)).apply()
        }

    private fun secret(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .build())
        return gen.generateKey()
    }

    private companion object {
        const val ALIAS = "jarvis_api_key"
        const val TRANSFORM = "AES/GCM/NoPadding"
    }
}
