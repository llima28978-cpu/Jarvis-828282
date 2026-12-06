package com.jarvis.assistant

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.jarvis.assistant.core.AuthGate
import com.jarvis.assistant.core.CameraBridge
import com.jarvis.assistant.core.Panel
import com.jarvis.assistant.core.UiState
import com.jarvis.assistant.services.JarvisService
import com.jarvis.assistant.ui.Hooks
import com.jarvis.assistant.ui.JarvisScreen

class MainActivity : FragmentActivity() {
    private val controller get() = (application as JarvisApp).controller
    private var assistRequested = false

    private val permissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        startListening()
    }

    private val pickVault = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                contentResolver.takePersistableUriPermission(uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            }
            controller.prefs.vaultUri = uri.toString()
            UiState.status = "Cofre do Obsidian escolhido."
        }
    }

    private val saveMemory = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            val ok = runCatching {
                contentResolver.openOutputStream(uri, "wt")?.use { it.write(controller.memory.exportJson().toByteArray()) }
            }.isSuccess
            UiState.status = if (ok) "Memória exportada." else "Não consegui exportar a memória."
        }
    }

    private val loadMemory = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            UiState.status = runCatching {
                val text = contentResolver.openInputStream(uri)?.use { it.readBytes().take(1_000_000).toByteArray().decodeToString() }.orEmpty()
                "Memória importada: ${controller.memory.importJson(text)} itens."
            }.getOrDefault("Arquivo de memória inválido.")
        }
    }

    private var cameraDone: ((Boolean) -> Unit)? = null
    private val takePhoto = registerForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        cameraDone?.invoke(ok)
        cameraDone = null
    }

    private fun showAuth(done: (Boolean) -> Unit) {
        try {
            val auth = if (Build.VERSION.SDK_INT >= 30)
                BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
            else BiometricManager.Authenticators.DEVICE_CREDENTIAL
            if (BiometricManager.from(this).canAuthenticate(auth) != BiometricManager.BIOMETRIC_SUCCESS) { done(false); return }
            val info = BiometricPrompt.PromptInfo.Builder()
                .setTitle("JARVIS").setSubtitle("Confirme que é você").setAllowedAuthenticators(auth).build()
            BiometricPrompt(this, ContextCompat.getMainExecutor(this), object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = done(true)
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) = done(false)
            }).authenticate(info)
        } catch (e: Exception) {
            done(false)
        }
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
        setContent {
            JarvisScreen(controller, Hooks(
                permissions = ::requestAll,
                startListening = ::startListening,
                pickVault = { pickVault.launch(null) },
                exportMemory = { saveMemory.launch("jarvis-memoria.json") },
                importMemory = { loadMemory.launch(arrayOf("*/*")) },
            ))
        }
        if (!hasMicrophone()) requestAll()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_ASSIST) assistRequested = true
    }

    override fun onStart() {
        super.onStart()
        JarvisApp.visible = true
        AuthGate.prompt = ::showAuth
        CameraBridge.take = { file, done ->
            cameraDone = done
            takePhoto.launch(FileProvider.getUriForFile(this, "$packageName.files", file))
        }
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
        AuthGate.prompt = null
        CameraBridge.take = null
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
            Manifest.permission.READ_CALENDAR,
        )
        if (Build.VERSION.SDK_INT >= 33) list.add(Manifest.permission.POST_NOTIFICATIONS)
        permissions.launch(list.toTypedArray())
    }
}
