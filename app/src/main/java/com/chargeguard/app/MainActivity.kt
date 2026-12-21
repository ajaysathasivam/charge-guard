package com.chargeguard.app

import android.Manifest
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var tvStatus: TextView
    private lateinit var switchEnabled: Switch
    private lateinit var etTargetPercent: EditText
    private lateinit var etSmsPhone: EditText
    private lateinit var etSmsDelay: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvStatus = findViewById(R.id.tvStatus)
        switchEnabled = findViewById(R.id.switchEnabled)
        etTargetPercent = findViewById(R.id.etTargetPercent)
        etSmsPhone = findViewById(R.id.etSmsPhone)
        etSmsDelay = findViewById(R.id.etSmsDelay)

        loadSettings()
        requestRuntimePermissions()
        refreshBatteryStatus()

        switchEnabled.setOnCheckedChangeListener { _, isChecked ->
            Prefs.setEnabled(this, isChecked)
            if (isChecked && isCurrentlyCharging()) {
                ContextCompat.startForegroundService(this, Intent(this, ChargeGuardService::class.java))
            } else if (!isChecked) {
                stopService(Intent(this, ChargeGuardService::class.java))
            }
        }

        findViewById<Button>(R.id.btnSave).setOnClickListener {
            val target = etTargetPercent.text.toString().toIntOrNull() ?: 80
            val delay = etSmsDelay.text.toString().toIntOrNull() ?: 1
            Prefs.setTargetPercent(this, target)
            Prefs.setSmsPhone(this, etSmsPhone.text.toString())
            Prefs.setSmsDelayMinutes(this, delay)
            refreshBatteryStatus()
            Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show()
        }

        findViewById<Button>(R.id.btnBypassOnce).setOnClickListener {
            Prefs.setBypassOnce(this, true)
            Toast.makeText(this, "Bypassed for this charging session", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onResume() {
        super.onResume()
        refreshBatteryStatus()
    }

    private fun loadSettings() {
        switchEnabled.isChecked = Prefs.isEnabled(this)
        etTargetPercent.setText(Prefs.getTargetPercent(this).toString())
        etSmsPhone.setText(Prefs.getSmsPhone(this))
        etSmsDelay.setText(Prefs.getSmsDelayMinutes(this).toString())
    }

    private fun refreshBatteryStatus() {
        val intent = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val pct = if (level >= 0 && scale > 0) (level * 100) / scale else -1
        val target = Prefs.getTargetPercent(this)

        tvStatus.text = when {
            pct < 0 -> "Battery: unknown"
            charging -> "Charging: $pct% (alert at $target%)"
            else -> "Not charging: $pct% (alert at $target%)"
        }
    }

    private fun isCurrentlyCharging(): Boolean {
        val intent = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        return status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
    }

    private fun requestRuntimePermissions() {
        val needed = mutableListOf<String>()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.SEND_SMS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            needed.add(Manifest.permission.SEND_SMS)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            needed.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (needed.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, needed.toTypedArray(), 100)
        }
    }
}
