package com.gallerybridge.sender

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.Gravity
import android.widget.*
import androidx.core.content.ContextCompat

class SenderActivity : Activity() {
    private lateinit var secret: EditText
    private lateinit var relay: EditText
    private lateinit var status: TextView
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply { orientation=1; setPadding(28,40,28,24); gravity=Gravity.CENTER_VERTICAL }
        root.addView(TextView(this).apply { text="GalleryBridge Sender"; textSize=26f })
        root.addView(TextView(this).apply { text="Keep this phone at home. It sends requested files directly through an encrypted live connection; it does not upload a stored gallery."; textSize=16f; setPadding(0,12,0,18) })
        secret = EditText(this).apply { hint="Paste pairing secret from WhatsApp"; isSingleLine=true }
        relay = EditText(this).apply { hint="Relay address (wss://...)"; setText("wss://gallerybridge.dilshanegs.workers.dev") ; isSingleLine=true }
        status = TextView(this).apply { text="Step 1: allow gallery access, then connect."; setPadding(0,16,0,16) }
        val allow = Button(this).apply { text="Allow photos and videos"; setOnClickListener {
            val permissions = if (android.os.Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO)
                else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
            requestPermissions(permissions, 11)
        } }
        val start = Button(this).apply { text="Start sender"; setOnClickListener { startSender() } }
        root.addView(secret); root.addView(relay); root.addView(allow); root.addView(start); root.addView(status); setContentView(root)
    }
    private fun startSender() {
        val ok = if (android.os.Build.VERSION.SDK_INT >= 33)
            ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_IMAGES)==PackageManager.PERMISSION_GRANTED && ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_VIDEO)==PackageManager.PERMISSION_GRANTED
        else ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE)==PackageManager.PERMISSION_GRANTED
        if (!ok) { status.text="Please approve full photo access first."; return }
        val i=Intent(this, SenderService::class.java).putExtra("secret",secret.text.toString()).putExtra("relay",relay.text.toString())
        ContextCompat.startForegroundService(this,i); status.text="Sender starting. Keep the notification active."
    }
}
