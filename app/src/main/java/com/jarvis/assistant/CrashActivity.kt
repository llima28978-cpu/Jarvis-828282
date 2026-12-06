package com.jarvis.assistant

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.graphics.Color
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** Mostra o erro quando o app fecha sozinho, para dar para tirar um print. Roda em outro processo e só usa telas básicas. */
class CrashActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val trace = intent.getStringExtra("trace").orEmpty()
        val title = TextView(this).apply {
            text = "O JARVIS parou. Tire um print desta tela e envie."
            setTextColor(Color.parseColor("#00E5FF"))
            textSize = 15f
        }
        val body = TextView(this).apply {
            text = trace
            setTextColor(Color.WHITE)
            textSize = 10f
            setTextIsSelectable(true)
        }
        val copy = Button(this).apply {
            text = "Copiar erro"
            setOnClickListener {
                getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("erro", trace))
                text = "Copiado"
            }
        }
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 24, 24, 24)
            addView(title)
            addView(copy)
            addView(body)
        }
        setContentView(ScrollView(this).apply { setBackgroundColor(Color.BLACK); addView(column) })
    }
}
