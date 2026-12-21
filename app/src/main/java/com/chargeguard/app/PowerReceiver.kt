package com.chargeguard.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat

class PowerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_POWER_CONNECTED -> {
                if (Prefs.isEnabled(context)) {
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
