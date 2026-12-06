package com.jarvis.assistant.actions

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.jarvis.assistant.JarvisApp
import com.jarvis.assistant.ai.GeminiClient
import com.jarvis.assistant.core.CameraBridge
import com.jarvis.assistant.data.Prefs
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.coroutines.resume

/** Tira uma foto e pede ao Gemini para responder sobre ela. A foto é apagada em seguida. */
class VisionActions(private val context: Context, private val prefs: Prefs) {

    suspend fun look(question: String): String {
        val take = CameraBridge.take
        if (!JarvisApp.visible || take == null) return "FALHA: deixe o JARVIS aberto na tela para usar a câmera."
        val file = File(context.cacheDir, "photos/shot.jpg")
        file.parentFile?.mkdirs()
        file.delete()
        val ok = suspendCancellableCoroutine<Boolean> { c -> take(file) { r -> if (c.isActive) c.resume(r) } }
        try {
            if (!ok || !file.exists() || file.length() == 0L) return "CANCELADO: nenhuma foto foi tirada."
            val jpeg = shrink(file) ?: return "FALHA: não consegui ler a foto."
            return GeminiClient().describe(prefs.apiKey, prefs.model, question, jpeg)
        } catch (e: Exception) {
            return "FALHA: ${e.message ?: "erro ao analisar a foto"}"
        } finally {
            file.delete()
        }
    }

    private fun shrink(file: File): ByteArray? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1600) sample *= 2
        val bitmap = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 80, out)
        bitmap.recycle()
        return out.toByteArray()
    }
}
