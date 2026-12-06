package com.jarvis.assistant.core

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class Mode { OFF, IDLE, LISTENING, THINKING, SPEAKING }
enum class Panel { NONE, SETTINGS, MEMORY, REMINDERS, NOTIFICATIONS }

object UiState {
    var mode by mutableStateOf(Mode.OFF)
    var heard by mutableStateOf("")
    var reply by mutableStateOf("")
    var status by mutableStateOf("")
    var panel by mutableStateOf(Panel.NONE)
    /** Texto da ação aguardando "confirmar" ou "cancelar". */
    var pending by mutableStateOf<String?>(null)
}
