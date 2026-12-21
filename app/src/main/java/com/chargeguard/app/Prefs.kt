package com.chargeguard.app

import android.content.Context

object Prefs {
    private const val PREFS_NAME = "charge_guard_prefs"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_TARGET_PERCENT = "target_percent"
    private const val KEY_SMS_PHONE = "sms_phone"
    private const val KEY_SMS_DELAY_MIN = "sms_delay_min"
    private const val KEY_BYPASS_ONCE = "bypass_once"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ENABLED, true)

    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    fun getTargetPercent(context: Context): Int =
        prefs(context).getInt(KEY_TARGET_PERCENT, 80)

    fun setTargetPercent(context: Context, percent: Int) {
        prefs(context).edit().putInt(KEY_TARGET_PERCENT, percent.coerceIn(10, 100)).apply()
    }

    fun getSmsPhone(context: Context): String =
        prefs(context).getString(KEY_SMS_PHONE, "") ?: ""

    fun setSmsPhone(context: Context, phone: String) {
        prefs(context).edit().putString(KEY_SMS_PHONE, phone.trim()).apply()
    }

    fun getSmsDelayMinutes(context: Context): Int =
        prefs(context).getInt(KEY_SMS_DELAY_MIN, 1)

    fun setSmsDelayMinutes(context: Context, minutes: Int) {
        prefs(context).edit().putInt(KEY_SMS_DELAY_MIN, minutes.coerceAtLeast(1)).apply()
    }

    fun isBypassOnce(context: Context): Boolean =
        prefs(context).getBoolean(KEY_BYPASS_ONCE, false)

    fun setBypassOnce(context: Context, bypass: Boolean) {
        prefs(context).edit().putBoolean(KEY_BYPASS_ONCE, bypass).apply()
    }
}
