package com.jarvis.assistant.actions

import com.jarvis.assistant.core.Panel
import com.jarvis.assistant.core.UiState
import com.jarvis.assistant.core.WeatherInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Clima pela Open-Meteo (gratuita, sem chave). */
class Weather {
    private fun get(url: String): JSONObject {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 10_000
            c.readTimeout = 15_000
            if (c.responseCode !in 200..299) throw IllegalStateException("erro ${c.responseCode}")
            return JSONObject(c.inputStream.bufferedReader().use { it.readText() })
        } finally {
            c.disconnect()
        }
    }

    private fun describe(code: Int) = when (code) {
        0 -> "céu limpo"
        1, 2 -> "poucas nuvens"
        3 -> "nublado"
        45, 48 -> "neblina"
        in 51..57 -> "garoa"
        in 61..67 -> "chuva"
        in 71..77 -> "neve"
        in 80..82 -> "pancadas de chuva"
        in 95..99 -> "trovoada"
        else -> "tempo instável"
    }

    /** Consulta o clima sem mexer na tela. Devolve os dados do mapa (ou null) e o texto para falar. */
    suspend fun load(city: String): Pair<WeatherInfo?, String> = try {
        withContext(Dispatchers.IO) {
            val q = URLEncoder.encode(city.trim(), "UTF-8")
            val places = get("https://geocoding-api.open-meteo.com/v1/search?name=$q&count=1&language=pt").optJSONArray("results")
            val place = places?.optJSONObject(0) ?: return@withContext null to "FALHA: não encontrei a cidade $city."
            val lat = place.getDouble("latitude")
            val lon = place.getDouble("longitude")
            val name = listOf(place.optString("name"), place.optString("admin1")).filter { it.isNotBlank() }.joinToString(", ")
            val w = get("https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
                "&current=temperature_2m,apparent_temperature,weather_code,wind_speed_10m" +
                "&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max&timezone=auto&forecast_days=1")
            val now = w.getJSONObject("current")
            val day = w.getJSONObject("daily")
            val text = "$name: ${now.getDouble("temperature_2m").toInt()} graus, sensação de " +
                "${now.getDouble("apparent_temperature").toInt()}, ${describe(now.getInt("weather_code"))}, " +
                "vento de ${now.getDouble("wind_speed_10m").toInt()} quilômetros por hora. Hoje: máxima de " +
                "${day.getJSONArray("temperature_2m_max").getDouble(0).toInt()}, mínima de " +
                "${day.getJSONArray("temperature_2m_min").getDouble(0).toInt()}, chance de chuva " +
                "${day.getJSONArray("precipitation_probability_max").optInt(0)} por cento."
            WeatherInfo(name, lat, lon, text) to text
        }
    } catch (e: Exception) {
        null to "FALHA: não consegui consultar o clima. Confira a internet."
    }

    suspend fun show(city: String): String {
        val (info, text) = load(city)
        if (info != null) {
            UiState.weather = info
            UiState.panel = Panel.WEATHER
        }
        return text
    }
}
