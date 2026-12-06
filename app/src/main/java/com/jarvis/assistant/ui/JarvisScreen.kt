package com.jarvis.assistant.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.assistant.core.*

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun JarvisScreen(controller: JarvisController, onRequestPermissions: () -> Unit, onStartRequested: () -> Unit) {
    MaterialTheme(colorScheme = darkColorScheme(primary = Cyan, surface = Color(0xFF03121C), onPrimary = Color.Black)) {
        Row(Modifier.fillMaxSize().background(Color.Black).safeDrawingPadding()) {
            Box(Modifier.weight(1f).fillMaxHeight()) {
                // Toque: falar ou interromper. Toque longo: ajustes.
                Orb(UiState.mode, Modifier.fillMaxSize().combinedClickable(
                    onClick = { if (controller.running) controller.tapOrb() else onStartRequested() },
                    onLongClick = { UiState.panel = Panel.SETTINGS },
                ))
                Hud(
                    when (UiState.mode) {
                        Mode.OFF -> "DESLIGADO"
                        Mode.IDLE -> "DIGA \"EI, JARVIS\""
                        Mode.LISTENING -> "OUVINDO"
                        Mode.THINKING -> "PROCESSANDO"
                        Mode.SPEAKING -> "FALANDO"
                    },
                    Modifier.align(Alignment.TopCenter).padding(12.dp), Cyan,
                )
                // Resposta no centro, sobre a teia.
                if (UiState.reply.isNotBlank()) {
                    Hud(UiState.reply, Modifier.align(Alignment.Center).padding(horizontal = 32.dp), Cyan)
                }
                Column(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (UiState.status.isNotBlank()) Hud(UiState.status, Modifier, Color(0xFFFFB74D))
                    if (UiState.heard.isNotBlank()) Hud(UiState.heard, Modifier, Color.Gray)
                    UiState.pending?.let {
                        Row(
                            Modifier.padding(top = 8.dp).border(1.dp, Cyan, RoundedCornerShape(8.dp)).padding(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Button(onClick = { controller.answerPending(true) }) { Text("Confirmar") }
                            OutlinedButton(onClick = { controller.answerPending(false) }) { Text("Cancelar") }
                        }
                    }
                }
            }
            if (UiState.panel != Panel.NONE) {
                SidePanel(controller, onRequestPermissions, Modifier.weight(0.9f).fillMaxHeight())
            }
        }
    }
}

@Composable
private fun Hud(text: String, modifier: Modifier, color: Color) {
    Text(text, modifier, color = color, fontSize = 14.sp, fontFamily = FontFamily.Monospace,
        textAlign = TextAlign.Center, maxLines = 4, overflow = TextOverflow.Ellipsis)
}
