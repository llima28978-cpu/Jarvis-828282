package com.jarvis.assistant.core

import java.io.File

/** Ponte para tirar foto: só existe com o app aberto na tela. */
object CameraBridge {
    var take: ((File, (Boolean) -> Unit) -> Unit)? = null
}
