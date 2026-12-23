package com.chargeguard.app

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.android.material.textfield.TextInputEditText

class MainActivity : AppCompatActivity() {

    private lateinit var tvBatteryPercent: TextView
    private lateinit var tvStatus: TextView
    private lateinit var progressBattery: LinearProgressIndicator
    private lateinit var switchEnabled: MaterialSwitch
    private lateinit var etTargetPercent: TextInputEditText
    private lateinit var etSmsPhone: TextInputEditText
    private lateinit var etSmsDelay: TextInputEditText
    private var btnTestAlert: MaterialButton? = null

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != Intent.ACTION_BATTERY_CHANGED) return
            updateBatteryUi(intent)
            ensureServiceState(intent)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvBatteryPercent = findViewById(R.id.tvBatteryPercent)
        tvStatus = findViewById(R.id.tvStatus)
        progressBattery = findViewById(R.id.progressBattery)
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

        findViewById<MaterialButton>(R.id.btnSave).setOnClickListener {
            val target = etTargetPercent.text.toString().toIntOrNull() ?: 80
            val delay = etSmsDelay.text.toString().toIntOrNull() ?: 1
            Prefs.setTargetPercent(this, target)
            Prefs.setSmsPhone(this, etSmsPhone.text.toString())
            Prefs.setSmsDelayMinutes(this, delay)
            loadSettings()
            refreshBatteryStatus()
            ensureServiceState()
            Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show()
        }

        findViewById<MaterialButton>(R.id.btnBypassOnce).setOnClickListener {
            Prefs.setBypassOnce(this, true)
            stopService(Intent(this, ChargeGuardService::class.java))
            ChargeGuardService.isTestRunning = false
            syncTestButton()
            Toast.makeText(this, "Bypassed for this charging session", Toast.LENGTH_SHORT).show()
        }

        findViewById<MaterialButton>(R.id.btnSettings).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        btnTestAlert = findViewById(R.id.btnTestAlert)
        if (BuildConfig.DEBUG) {
            btnTestAlert?.visibility = android.view.View.VISIBLE
            syncTestButton()
            btnTestAlert?.setOnClickListener {
                if (!ChargeGuardService.isTestRunning) {
                    val testIntent = Intent(this, ChargeGuardService::class.java).apply {
                        action = ChargeGuardService.ACTION_TEST_ALERT
                    }
                    ContextCompat.startForegroundService(this, testIntent)
                    ChargeGuardService.isTestRunning = true
                    syncTestButton()
                    Toast.makeText(this, "Test alert started — tap again to stop", Toast.LENGTH_SHORT).show()
                } else {
                    stopService(Intent(this, ChargeGuardService::class.java))
                    ChargeGuardService.isTestRunning = false
                    syncTestButton()
                    Toast.makeText(this, "Test alert stopped", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val intent = registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        updateBatteryUi(intent)
        ensureServiceState(intent)
    }

    override fun onStop() {
        super.onStop()
        try {
            unregisterReceiver(batteryReceiver)
        } catch (_: IllegalArgumentException) {
            // Already unregistered
        }
    }

    override fun onResume() {
        super.onResume()
        loadSettings()
        refreshBatteryStatus()
        ensureServiceState()
        syncTestButton()
    }

    private fun syncTestButton() {
        btnTestAlert?.text = if (ChargeGuardService.isTestRunning) "Stop Test Alert" else "Test Alert (Dev)"
    }

    private fun loadSettings() {
        switchEnabled.isChecked = Prefs.isEnabled(this)
        etTargetPercent.setText(Prefs.getTargetPercent(this).toString())
        etSmsPhone.setText(Prefs.getSmsPhone(this))
        etSmsDelay.setText(Prefs.getSmsDelayMinutes(this).toString())
    }

    private fun refreshBatteryStatus() {
        val intent = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        updateBatteryUi(intent)
    }

    private fun updateBatteryUi(intent: Intent?) {
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val pct = if (level >= 0 && scale > 0) (level * 100) / scale else -1
        val target = Prefs.getTargetPercent(this)

        tvBatteryPercent.text = if (pct >= 0) "$pct%" else "--%"
        progressBattery.setProgressCompat(if (pct >= 0) pct else 0, true)

        tvStatus.text = when {
            pct < 0 -> "Battery status unknown"
            charging -> "Charging — alert at $target%"
            else -> "Not charging — alert at $target%"
        }
    }

    private fun ensureServiceState(batteryIntent: Intent? = null) {
        if (!Prefs.isEnabled(this) || Prefs.isBypassOnce(this)) return
        val intent = batteryIntent ?: registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        if (charging) {
            ContextCompat.startForegroundService(this, Intent(this, ChargeGuardService::class.java))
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
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            needed.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.SEND_SMS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            needed.add(Manifest.permission.SEND_SMS)
        }
        if (needed.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, needed.toTypedArray(), 100)
        }
    }
}
