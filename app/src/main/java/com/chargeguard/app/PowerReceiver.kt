package com.chargeguard.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.core.content.ContextCompat

class PowerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_POWER_CONNECTED -> {
                if (Prefs.isEnabled(context) && !Prefs.isBypassOnce(context)) {
                    val serviceIntent = Intent(context, ChargeGuardService::class.java)
                    ContextCompat.startForegroundService(context, serviceIntent)
                }
            }

            Intent.ACTION_BOOT_COMPLETED -> {
                if (!Prefs.isEnabled(context) || Prefs.isBypassOnce(context)) return
                val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
                val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                    status == BatteryManager.BATTERY_STATUS_FULL
                if (charging) {
                    val serviceIntent = Intent(context, ChargeGuardService::class.java)
                    ContextCompat.startForegroundService(context, serviceIntent)
                }
            }

            Intent.ACTION_POWER_DISCONNECTED -> {
                Prefs.setBypassOnce(context, false)
                context.stopService(Intent(context, ChargeGuardService::class.java))
            }
        }
    }
}
