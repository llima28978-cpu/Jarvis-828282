package com.jarvis.assistant.core

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class Mode { OFF, IDLE, LISTENING, THINKING, SPEAKING }
enum class Panel { NONE, SETTINGS, MEMORY, REMINDERS, NOTIFICATIONS, WEATHER, DIAGNOSTICS, HISTORY }

data class WeatherInfo(val place: String, val lat: Double, val lon: Double, val summary: String)

object UiState {
    var mode by mutableStateOf(Mode.OFF)
    var heard by mutableStateOf("")
    var reply by mutableStateOf("")
    var status by mutableStateOf("")
    var panel by mutableStateOf(Panel.NONE)
    /** Texto da ação aguardando "confirmar" ou "cancelar". */
    var weather by mutableStateOf<WeatherInfo?>(null)
    /** Volume atual (0 a 1) da voz do usuário ou do Jarvis; faz a esfera reagir. */
    var level by mutableStateOf(0f)
    var pending by mutableStateOf<String?>(null)
}
