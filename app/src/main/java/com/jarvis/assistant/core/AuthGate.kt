package com.jarvis.assistant.core

import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** Ponte entre as ferramentas e a tela de desbloqueio (digital, rosto ou PIN), que só existe com o app aberto. */
object AuthGate {
    var prompt: (((Boolean) -> Unit) -> Unit)? = null

    suspend fun check(): Boolean {
        val show = prompt ?: return false
        return suspendCancellableCoroutine { c -> show { ok -> if (c.isActive) c.resume(ok) } }
    }
}
