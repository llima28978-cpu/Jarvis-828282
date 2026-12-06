package com.jarvis.assistant.actions

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager

class DeviceActions(private val context: Context) {

    fun volume(action: String, level: Int): String {
        val audio = context.getSystemService(AudioManager::class.java)
        val stream = AudioManager.STREAM_MUSIC
        val max = audio.getStreamMaxVolume(stream)
        val step = maxOf(1, max / 5)
        val now = audio.getStreamVolume(stream)
        val target = when (action) {
            "aumentar" -> now + step
            "diminuir" -> now - step
            "mudo" -> 0
            "definir" -> if (level in 0..100) level * max / 100 else return "FALHA: informe o nível de 0 a 100."
            else -> return "FALHA: ação desconhecida."
        }.coerceIn(0, max)
        return try {
            audio.setStreamVolume(stream, target, AudioManager.FLAG_SHOW_UI)
            "Volume de mídia em ${target * 100 / max} por cento."
        } catch (e: SecurityException) {
            "FALHA: o modo Não Perturbe impede a mudança de volume."
        }
    }

    fun torch(on: Boolean): String = try {
        val cameras = context.getSystemService(CameraManager::class.java)
        val id = cameras.cameraIdList.firstOrNull {
            cameras.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        }
        if (id == null) "FALHA: este aparelho não tem lanterna."
        else {
            cameras.setTorchMode(id, on)
            if (on) "Lanterna ligada." else "Lanterna desligada."
        }
    } catch (e: Exception) {
        "FALHA: a lanterna está indisponível, talvez a câmera esteja em uso."
    }
}
