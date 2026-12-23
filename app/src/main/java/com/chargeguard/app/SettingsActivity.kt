package com.chargeguard.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.card.MaterialCardView

class SettingsActivity : AppCompatActivity() {

    private val exportLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        try {
            val json = Prefs.exportToJson(this)
            contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
            Toast.makeText(this, "Settings exported", Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {
            Toast.makeText(this, "Export failed", Toast.LENGTH_SHORT).show()
        }
    }

    private val importLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        try {
            val json = contentResolver.openInputStream(uri)?.use { stream ->
                val maxBytes = 64 * 1024
                val buffer = ByteArray(maxBytes + 1)
                val read = stream.read(buffer)
                if (read > maxBytes) {
                    Toast.makeText(this, "Settings file is too large", Toast.LENGTH_SHORT).show()
                    return@registerForActivityResult
                }
                if (read <= 0) "" else String(buffer, 0, read, Charsets.UTF_8)
            } ?: ""
            if (Prefs.importFromJson(this, json)) {
                Toast.makeText(this, "Settings imported", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "Invalid settings file", Toast.LENGTH_SHORT).show()
            }
        } catch (_: Exception) {
            Toast.makeText(this, "Import failed", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        val toolbar = findViewById<MaterialToolbar>(R.id.toolbar)
        toolbar.setNavigationOnClickListener { finish() }

        findViewById<MaterialCardView>(R.id.itemConfiguration).setOnClickListener {
            startActivity(Intent(this, ConfigurationActivity::class.java))
        }

        findViewById<MaterialCardView>(R.id.itemExport).setOnClickListener {
            exportLauncher.launch("charge-guard-settings.json")
        }

        findViewById<MaterialCardView>(R.id.itemImport).setOnClickListener {
            importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
        }

        findViewById<MaterialCardView>(R.id.itemBatteryOptimization).setOnClickListener {
            val pm = getSystemService(PowerManager::class.java)
            if (pm != null && !pm.isIgnoringBatteryOptimizations(packageName)) {
                try {
                    val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                        data = Uri.parse("package:$packageName")
                    }
                    startActivity(intent)
                } catch (_: Exception) {
                    startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                }
            } else {
                Toast.makeText(this, "Battery optimization already disabled", Toast.LENGTH_SHORT).show()
            }
        }
    }
}
