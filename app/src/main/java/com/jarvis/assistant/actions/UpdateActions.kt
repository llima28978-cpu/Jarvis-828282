package com.jarvis.assistant.actions

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Compara a versão instalada com a última compilação bem-sucedida do repositório. */
class UpdateActions(private val context: Context, private val apps: AppActions) {
    private val repo = "llima28978-cpu/Jarvis-828282"

    suspend fun check(): String = withContext(Dispatchers.IO) {
        try {
            val installed = context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
            if (installed.endsWith("-local")) return@withContext "Esta versão não veio do GitHub, então não sei compará-la."
            val c = URL("https://api.github.com/repos/$repo/actions/runs?status=success&per_page=1").openConnection() as HttpURLConnection
            try {
                c.connectTimeout = 10_000
                c.readTimeout = 15_000
                c.setRequestProperty("Accept", "application/vnd.github+json")
                if (c.responseCode !in 200..299) return@withContext "FALHA: não consegui consultar o GitHub (erro ${c.responseCode})."
                val run = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
                    .getJSONArray("workflow_runs").optJSONObject(0) ?: return@withContext "FALHA: não há compilações no repositório."
                val sha = run.getString("head_sha").take(7)
                if (installed.endsWith(sha)) "Você já está na versão mais recente."
                else {
                    apps.openUrl(run.getString("html_url"))
                    "Há uma versão mais nova. Abri a página da compilação: baixe o jarvis-apk em Artifacts e instale por cima."
                }
            } finally {
                c.disconnect()
            }
        } catch (e: Exception) {
            "FALHA: não consegui verificar atualizações. Confira a internet."
        }
    }
}
