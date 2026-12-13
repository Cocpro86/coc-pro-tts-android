package com.cocpro.tts

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(36, 48, 36, 48)
        }
        val title = TextView(this).apply {
            text = getString(R.string.status_title)
            textSize = 23f
        }
        val info = TextView(this).apply {
            text = getString(R.string.status_message)
            textSize = 16f
            setPadding(0, 24, 0, 24)
        }
        val button = Button(this).apply {
            text = getString(R.string.open_settings)
            setOnClickListener {
                startActivity(Intent("com.android.settings.TTS_SETTINGS"))
            }
        }
        val privacy = TextView(this).apply {
            text = getString(R.string.privacy)
            textSize = 13f
            setPadding(0, 24, 0, 0)
        }
        container.addView(title)
        container.addView(info)
        container.addView(button)
        container.addView(privacy)
        setContentView(container)
    }
}
