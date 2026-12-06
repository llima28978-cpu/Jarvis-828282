package com.jarvis.assistant.voice

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Base64
import com.jarvis.assistant.core.UiState
import com.jarvis.assistant.data.Prefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Voz natural pelo Gemini (modelo TTS). Devolve false se algo falhar, para o Android falar no lugar. */
class GeminiVoice(private val prefs: Prefs) {
    private var track: AudioTrack? = null

    companion object {
        const val MODEL = "gemini-3.8-flash-tts"
        /** Vozes masculinas da lista do Google. */
        val VOICES = listOf("Charon", "Orus", "Fenrir", "Algenib", "Alnilam", "Achird", "Puck")
    }

    private class Audio(val pcm: ByteArray, val rate: Int)

    suspend fun speak(text: String): Boolean {
        val audio = try { fetch(text) } catch (e: Exception) { null } ?: return false
        return play(audio)
    }

    fun stop() {
        runCatching { track?.stop() }
    }

    private suspend fun fetch(text: String): Audio? = withContext(Dispatchers.IO) {
        val voice = prefs.geminiVoice.takeIf { it in VOICES } ?: VOICES[0]
        val body = JSONObject()
            .put("contents", JSONArray().put(JSONObject().put("parts", JSONArray().put(JSONObject()
                .put("text", "Fale em português do Brasil, com voz masculina grave, calma e elegante: $text")))))
            .put("generationConfig", JSONObject()
                .put("responseModalities", JSONArray().put("AUDIO"))
                .put("speechConfig", JSONObject().put("voiceConfig", JSONObject()
                    .put("prebuiltVoiceConfig", JSONObject().put("voiceName", voice)))))
        val c = URL("https://generativelanguage.googleapis.com/v1beta/models/$MODEL:generateContent")
            .openConnection() as HttpURLConnection
        try {
            c.requestMethod = "POST"
            c.connectTimeout = 8_000
            c.readTimeout = 15_000
            c.doOutput = true
            c.setRequestProperty("content-type", "application/json")
            c.setRequestProperty("x-goog-api-key", prefs.apiKey)
            c.outputStream.use { it.write(body.toString().toByteArray()) }
            if (c.responseCode !in 200..299) return@withContext null
            val json = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
            val parts = json.getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts")
            for (i in 0 until parts.length()) {
                val inline = parts.getJSONObject(i).optJSONObject("inlineData") ?: continue
                val raw = Base64.decode(inline.getString("data"), Base64.DEFAULT)
                return@withContext decode(raw, inline.optString("mimeType"))
            }
            null
        } finally {
            c.disconnect()
        }
    }

    /** Aceita tanto WAV (cabeçalho de 44 bytes) quanto PCM puro de 16 bits. */
    private fun decode(raw: ByteArray, mime: String): Audio? {
        if (raw.size < 100) return null
        val riff = raw[0] == 'R'.code.toByte() && raw[1] == 'I'.code.toByte() && raw[2] == 'F'.code.toByte()
        if (riff) {
            val rate = (raw[24].toInt() and 0xff) or ((raw[25].toInt() and 0xff) shl 8) or
                ((raw[26].toInt() and 0xff) shl 16) or ((raw[27].toInt() and 0xff) shl 24)
            return Audio(raw.copyOfRange(44, raw.size), rate.takeIf { it in 8000..48000 } ?: 24000)
        }
        val rate = Regex("rate=(\\d+)").find(mime)?.groupValues?.get(1)?.toIntOrNull() ?: 24000
        return Audio(raw, rate)
    }

    /** Volume (0 a 1) do trecho que está tocando, para a esfera acompanhar a voz. */
    private fun levelAt(pcm: ByteArray, frame: Int): Float {
        var i = (frame * 2).coerceAtLeast(0)
        val end = minOf(i + 1920, pcm.size - 1)
        var sum = 0.0
        var n = 0
        while (i < end) {
            val s = ((pcm[i].toInt() and 0xff) or (pcm[i + 1].toInt() shl 8)).toShort().toInt()
            sum += s.toDouble() * s
            n++
            i += 2
        }
        return if (n == 0) 0f else (Math.sqrt(sum / n) / 7000.0).toFloat().coerceIn(0f, 1f)
    }

    private suspend fun play(audio: Audio): Boolean {
        val t = try {
            AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                .setAudioFormat(AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(audio.rate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(audio.pcm.size)
                .build()
        } catch (e: Exception) {
            return false
        }
        val frames = audio.pcm.size / 2
        track = t
        try {
            t.write(audio.pcm, 0, audio.pcm.size)
            t.play()
            val limit = System.currentTimeMillis() + frames * 1000L / audio.rate + 1500
            while (t.playState == AudioTrack.PLAYSTATE_PLAYING &&
                t.playbackHeadPosition < frames && System.currentTimeMillis() < limit) {
                UiState.level = levelAt(audio.pcm, t.playbackHeadPosition)
                delay(40)
            }
        } finally {
            UiState.level = 0f
            runCatching { t.stop() }
            t.release()
            if (track === t) track = null
        }
        return true
    }
}
