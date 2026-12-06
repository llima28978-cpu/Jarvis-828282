package com.jarvis.assistant.ui

import android.content.Context
import android.content.Intent
import android.annotation.SuppressLint
import android.net.Uri
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.ui.viewinterop.AndroidView
import com.jarvis.assistant.actions.Diagnostics
import android.provider.Settings
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.height
import androidx.compose.ui.unit.sp
import com.jarvis.assistant.actions.Reminders
import com.jarvis.assistant.data.ActionLog
import com.jarvis.assistant.core.*
import com.jarvis.assistant.services.NotificationService
import com.jarvis.assistant.services.ScreenService

@Composable
fun SidePanel(controller: JarvisController, hooks: Hooks, modifier: Modifier) {
    val context = LocalContext.current
    Column(
        modifier.padding(8.dp).border(1.dp, Cyan.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
            .padding(12.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TextButton(onClick = { UiState.panel = Panel.NONE }) { Text("FECHAR") }
        when (UiState.panel) {
            Panel.SETTINGS -> SettingsContent(controller, hooks)
            Panel.MEMORY -> {
                Title("MEMÓRIA")
                Line(controller.memory.asText())
                OutlinedButton(onClick = {
                    controller.memory.clear()
                    controller.clearConversation()
                    UiState.panel = Panel.NONE
                }) { Text("Apagar toda a memória") }
            }
            Panel.REMINDERS -> { Title("LEMBRETES"); Line(Reminders(context).describe()) }
            Panel.NOTIFICATIONS -> {
                Title("NOTIFICAÇÕES")
                val items = NotificationService.list().take(15)
                if (items.isEmpty()) Line("Nada para mostrar, ou o acesso não foi autorizado.")
                items.forEach { Line("${it.app} • ${it.title}\n${it.text}") }
            }
            Panel.WEATHER -> WeatherContent()
            Panel.DIAGNOSTICS -> {
                Title("DIAGNÓSTICO")
                Diagnostics(context).report().forEach { (name, ok) ->
                    Text((if (ok) "✓ " else "✗ ") + name, color = if (ok) Cyan else Color(0xFFFFB74D), fontSize = 13.sp)
                }
                Access("Abrir ajustes para ativar") { UiState.panel = Panel.SETTINGS }
            }
            Panel.HISTORY -> {
                Title("HISTÓRICO")
                Line(ActionLog(context).describe())
                OutlinedButton(onClick = { ActionLog(context).clear(); UiState.panel = Panel.NONE }) { Text("Apagar histórico") }
            }
            Panel.NONE -> {}
        }
    }
}

@Composable
private fun SettingsContent(controller: JarvisController, hooks: Hooks) {
    val context = LocalContext.current
    var key by remember { mutableStateOf("") }
    var model by remember { mutableStateOf(controller.prefs.model) }
    var saved by remember { mutableStateOf(controller.prefs.apiKey.isNotBlank()) }

    Title("AJUSTES")
    Line(if (saved) "Chave da API: salva (cifrada neste aparelho)." else "Chave da API: não configurada.")
    OutlinedTextField(key, { key = it }, Modifier.fillMaxWidth(), singleLine = true,
        label = { Text("Chave da API do Gemini (AIza...)") }, visualTransformation = PasswordVisualTransformation())
    OutlinedTextField(model, { model = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Modelo") })
    Line("Chave gratuita do Google AI Studio: tem limite de pedidos por minuto e por dia. Se estourar, ele avisa; espere um pouco.")
    Button(onClick = {
        if (key.isNotBlank()) controller.prefs.apiKey = key
        controller.prefs.model = model
        saved = controller.prefs.apiKey.isNotBlank()
        key = ""
    }) { Text("Salvar") }

    var natural by remember { mutableStateOf(controller.prefs.naturalVoice) }
    var offline by remember { mutableStateOf(controller.prefs.offlineWake) }
    var continuous by remember { mutableStateOf(controller.prefs.continuous) }
    Title("VOZ E ESCUTA")
    Toggle("Voz natural (Gemini)", natural) { natural = it; controller.prefs.naturalVoice = it }
    Toggle("\"Ei, Jarvis\" offline (baixa 30 MB)", offline) { offline = it; controller.setOfflineWake(it) }

    Toggle("Modo conversa (fica ouvindo 2 min)", continuous) { continuous = it; controller.prefs.continuous = it }

    Title("PERMISSÕES")
    Access("Microfone, contatos, ligações, agenda, avisos", hooks.permissions)
    Access("Ler e responder notificações" + mark(NotificationService.instance != null)) {
        open(context, Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
    }
    Access("Navegar em apps (acessibilidade)" + mark(ScreenService.instance != null)) {
        open(context, Settings.ACTION_ACCESSIBILITY_SETTINGS)
    }
    Access("Sobrepor a outros apps (segundo plano)" + mark(Settings.canDrawOverlays(context))) {
        open(context, Settings.ACTION_MANAGE_OVERLAY_PERMISSION, "package:${context.packageName}")
    }
    Access("Detalhes do app (configurações restritas)") {
        open(context, Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}")
    }
    Title("DADOS")
    Access("Cofre do Obsidian" + mark(controller.prefs.vaultUri.isNotBlank())) { hooks.pickVault() }
    Access("Exportar memória (backup)") { hooks.exportMemory() }
    Access("Importar memória") { hooks.importMemory() }
    Access("Vozes do aparelho") { open(context, "com.android.settings.TTS_SETTINGS") }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun WeatherContent() {
    val info = UiState.weather
    Title("CLIMA")
    if (info == null) { Line("Peça: Ei, Jarvis, como está o clima em sua cidade?"); return }
    Line(info.summary)
    val url = "https://embed.windy.com/embed2.html?lat=${info.lat}&lon=${info.lon}&detailLat=${info.lat}&detailLon=${info.lon}" +
        "&zoom=7&level=surface&overlay=wind&product=ecmwf&menu=&message=&marker=true&calendar=now&type=map&location=coordinates&metricWind=km%2Fh&metricTemp=%C2%B0C"
    AndroidView(
        modifier = Modifier.fillMaxWidth().height(230.dp),
        factory = { ctx ->
            WebView(ctx).apply {
                setBackgroundColor(android.graphics.Color.BLACK)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                webViewClient = WebViewClient()
                loadUrl(url)
            }
        },
        update = { if (it.tag != url) { it.tag = url; it.loadUrl(url) } },
    )
    Line("Mapa de vento: Windy.com")
}

private fun mark(on: Boolean) = if (on) "  ✓" else ""

private fun open(context: Context, action: String, data: String? = null) {
    val intent = Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (data != null) intent.data = Uri.parse(data)
    runCatching { context.startActivity(intent) }
}

@Composable
private fun Toggle(label: String, on: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color.White, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Switch(on, change)
    }
}

@Composable private fun Title(text: String) = Text(text, color = Cyan, fontSize = 16.sp)
@Composable private fun Line(text: String) = Text(text, color = Color.White, fontSize = 13.sp)
@Composable private fun Access(label: String, onClick: () -> Unit) =
    OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) { Text(label, fontSize = 12.sp) }
