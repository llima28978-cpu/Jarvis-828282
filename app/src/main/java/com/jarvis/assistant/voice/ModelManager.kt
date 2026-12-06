package com.jarvis.assistant.voice

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipInputStream

/** Baixa uma única vez o modelo de voz offline (Vosk, português) e guarda no aparelho. */
object ModelManager {
    private const val NAME = "vosk-model-small-pt-0.3"
    private const val URL_ZIP = "https://alphacephei.com/vosk/models/$NAME.zip"

    fun dir(context: Context) = File(context.filesDir, NAME)
    fun installed(context: Context) = File(dir(context), "am/final.mdl").exists()

    suspend fun download(context: Context, progress: (String) -> Unit): Boolean = withContext(Dispatchers.IO) {
        val zip = File(context.cacheDir, "$NAME.zip")
        val tmp = File(context.filesDir, "$NAME.tmp")
        try {
            val c = URL(URL_ZIP).openConnection() as HttpURLConnection
            c.connectTimeout = 15_000
            c.readTimeout = 30_000
            if (c.responseCode !in 200..299) return@withContext false
            val total = c.contentLengthLong
            var done = 0L
            var shown = -1
            c.inputStream.use { input ->
                zip.outputStream().use { out ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        out.write(buffer, 0, n)
                        done += n
                        val pct = if (total > 0) (done * 100 / total).toInt() else -1
                        if (pct != shown && pct % 5 == 0) {
                            shown = pct
                            progress("Baixando o modelo de voz offline... $pct%")
                        }
                    }
                }
            }
            progress("Instalando o modelo de voz...")
            tmp.deleteRecursively()
            val root = tmp.canonicalPath + File.separator
            ZipInputStream(zip.inputStream().buffered()).use { zin ->
                var entry = zin.nextEntry
                while (entry != null) {
                    val target = File(tmp, entry.name)
                    // Impede que o zip escreva fora da pasta de destino.
                    require(target.canonicalPath.startsWith(root)) { "arquivo inválido no modelo" }
                    if (entry.isDirectory) target.mkdirs()
                    else {
                        target.parentFile?.mkdirs()
                        target.outputStream().use { zin.copyTo(it) }
                    }
                    entry = zin.nextEntry
                }
            }
            val inner = File(tmp, NAME)
            if (!inner.isDirectory) return@withContext false
            dir(context).deleteRecursively()
            val moved = inner.renameTo(dir(context))
            moved && installed(context)
        } catch (e: Exception) {
            false
        } finally {
            tmp.deleteRecursively()
            zip.delete()
        }
    }
}
