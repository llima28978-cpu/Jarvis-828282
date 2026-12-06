package com.jarvis.assistant

import android.app.Application
import com.jarvis.assistant.core.JarvisController

class JarvisApp : Application() {
    val controller by lazy { JarvisController(this) }

    companion object {
        /** True enquanto a tela do Jarvis está visível. */
        var visible = false
    }
}
