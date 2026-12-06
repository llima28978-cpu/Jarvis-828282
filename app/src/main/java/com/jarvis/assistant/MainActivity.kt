package com.jarvis.assistant

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.jarvis.assistant.core.Panel
import com.jarvis.assistant.core.UiState
import com.jarvis.assistant.services.JarvisService
import com.jarvis.assistant.ui.JarvisScreen

class MainActivity : ComponentActivity() {
    private val controller get() = (application as JarvisApp).controller
    private var assistRequested = false

    private val permissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        startListening()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        assistRequested = intent?.action == Intent.ACTION_ASSIST
        if (controller.prefs.apiKey.isBlank()) UiState.panel = Panel.SETTINGS
        setContent { JarvisScreen(controller, onRequestPermissions = ::requestAll, onStartRequested = ::startListening) }
        if (!hasMicrophone()) requestAll()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_ASSIST) assistRequested = true
    }

    override fun onStart() {
        super.onStart()
        JarvisApp.visible = true
    }

    override fun onResume() {
        super.onResume()
        startListening()
        if (assistRequested) {
            assistRequested = false
            controller.listenNow()
        }
    }

    override fun onStop() {
        JarvisApp.visible = false
        super.onStop()
    }

    private fun hasMicrophone() =
        checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    private fun startListening() {
        if (!hasMicrophone()) {
            UiState.status = "Permita o microfone: toque e segure a esfera para abrir os ajustes."
            return
        }
        if (!controller.running) JarvisService.start(this)
    }

    private fun requestAll() {
        val list = mutableListOf(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.CALL_PHONE,
            Manifest.permission.ANSWER_PHONE_CALLS,
        )
        if (Build.VERSION.SDK_INT >= 33) list.add(Manifest.permission.POST_NOTIFICATIONS)
        permissions.launch(list.toTypedArray())
    }
}
