package com.skaper.shortblock

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var tvStatus: TextView
    private lateinit var statusIndicator: View
    private lateinit var btnOpenAccessibility: Button
    private lateinit var btnOverlayPermission: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvStatus = findViewById(R.id.tv_status)
        statusIndicator = findViewById(R.id.status_indicator)
        btnOpenAccessibility = findViewById(R.id.btn_open_accessibility)
        btnOverlayPermission = findViewById(R.id.btn_overlay_permission)

        btnOpenAccessibility.setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }

        btnOverlayPermission.setOnClickListener {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
        }
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
    }

    private fun refreshStatus() {
        val serviceEnabled = isAccessibilityServiceEnabled()
        val overlayGranted = Settings.canDrawOverlays(this)

        if (serviceEnabled) {
            tvStatus.text = getString(R.string.status_active)
            statusIndicator.setBackgroundResource(R.drawable.indicator_active)
        } else {
            tvStatus.text = getString(R.string.status_inactive)
            statusIndicator.setBackgroundResource(R.drawable.indicator_inactive)
        }

        btnOverlayPermission.visibility = if (overlayGranted) View.GONE else View.VISIBLE
    }

    private fun isAccessibilityServiceEnabled(): Boolean {
        val serviceName = "$packageName/${ShortsBlockerService::class.java.name}"
        val enabledServices = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabledServices.split(":").any {
            it.equals(serviceName, ignoreCase = true)
        }
    }
}
