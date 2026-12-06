package com.jarvis.assistant.actions

import android.app.SearchManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.session.MediaSessionManager
import android.provider.MediaStore
import com.jarvis.assistant.services.NotificationService

class MusicActions(private val context: Context, private val apps: AppActions) {

    /** Controla o app que estiver tocando. Exige o acesso a notificações ativado para o Jarvis. */
    fun control(action: String): String {
        val manager = context.getSystemService(MediaSessionManager::class.java)
        val sessions = try {
            manager.getActiveSessions(ComponentName(context, NotificationService::class.java))
        } catch (e: SecurityException) {
            return "FALHA: ative o acesso a notificações do Jarvis para controlar a música."
        }
        val session = sessions.firstOrNull() ?: return "FALHA: nenhum app está tocando mídia agora."
        val controls = session.transportControls
        when (action) {
            "tocar" -> controls.play()
            "pausar" -> controls.pause()
            "proxima" -> controls.skipToNext()
            "anterior" -> controls.skipToPrevious()
            else -> return "FALHA: ação desconhecida."
        }
        return "Comando enviado ao app de mídia."
    }

    fun play(query: String): String = apps.launch(
        Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH)
            .putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*")
            .putExtra(SearchManager.QUERY, query),
        "Pedi ao app de música para tocar $query. Depende de o app aceitar o pedido.",
    )
}
