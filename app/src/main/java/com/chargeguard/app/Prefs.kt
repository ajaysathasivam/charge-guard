package com.chargeguard.app

import android.content.Context
import org.json.JSONObject
import java.util.Calendar

object Prefs {
    private const val PREFS_NAME = "charge_guard_prefs"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_TARGET_PERCENT = "target_percent"
    private const val KEY_SMS_PHONE = "sms_phone"
    private const val KEY_SMS_DELAY_MIN = "sms_delay_min"
    private const val KEY_BYPASS_ONCE = "bypass_once"
    private const val KEY_VOICE_MESSAGE = "voice_message"
    private const val KEY_ALARM_VOLUME = "alarm_volume"
    private const val KEY_REPEAT_INTERVAL_SEC = "repeat_interval_sec"
    private const val KEY_MOTION_THRESHOLD = "motion_threshold"
    private const val KEY_MAX_VOICE_REPEATS = "max_voice_repeats"
    private const val KEY_ALARM_SOUND_URI = "alarm_sound_uri"
    private const val KEY_QUIET_ENABLED = "quiet_enabled"
    private const val KEY_QUIET_START_HOUR = "quiet_start_hour"
    private const val KEY_QUIET_START_MIN = "quiet_start_min"
    private const val KEY_QUIET_END_HOUR = "quiet_end_hour"
    private const val KEY_QUIET_END_MIN = "quiet_end_min"
    private const val KEY_QUIET_VOLUME = "quiet_volume"
    const val DEFAULT_VOICE_MESSAGE = "This is not a normal ringtone. Please unplug the charger."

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

    fun getVoiceMessage(context: Context): String {
        val saved = prefs(context).getString(KEY_VOICE_MESSAGE, DEFAULT_VOICE_MESSAGE)
        return if (saved.isNullOrBlank()) DEFAULT_VOICE_MESSAGE else saved
    }

    fun setVoiceMessage(context: Context, message: String) {
        val value = message.trim().ifBlank { DEFAULT_VOICE_MESSAGE }
        prefs(context).edit().putString(KEY_VOICE_MESSAGE, value).apply()
    }

    fun getAlarmVolume(context: Context): Int =
        prefs(context).getInt(KEY_ALARM_VOLUME, 80)

    fun setAlarmVolume(context: Context, volume: Int) {
        prefs(context).edit().putInt(KEY_ALARM_VOLUME, volume.coerceIn(10, 100)).apply()
    }

    fun getRepeatIntervalSeconds(context: Context): Int =
        prefs(context).getInt(KEY_REPEAT_INTERVAL_SEC, 6)

    fun setRepeatIntervalSeconds(context: Context, seconds: Int) {
        prefs(context).edit().putInt(KEY_REPEAT_INTERVAL_SEC, seconds.coerceIn(2, 60)).apply()
    }

    fun getMotionThreshold(context: Context): Float =
        prefs(context).getFloat(KEY_MOTION_THRESHOLD, 1.8f)

    fun setMotionThreshold(context: Context, threshold: Float) {
        prefs(context).edit().putFloat(KEY_MOTION_THRESHOLD, threshold.coerceIn(0.5f, 10.0f)).apply()
    }

    fun getMaxVoiceRepeats(context: Context): Int =
        prefs(context).getInt(KEY_MAX_VOICE_REPEATS, 0)

    fun setMaxVoiceRepeats(context: Context, count: Int) {
        prefs(context).edit().putInt(KEY_MAX_VOICE_REPEATS, count.coerceIn(0, 20)).apply()
    }

    fun getAlarmSoundUri(context: Context): String =
        prefs(context).getString(KEY_ALARM_SOUND_URI, "") ?: ""

    fun setAlarmSoundUri(context: Context, uri: String) {
        prefs(context).edit().putString(KEY_ALARM_SOUND_URI, uri.trim()).apply()
    }

    fun isQuietHoursEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_QUIET_ENABLED, false)

    fun setQuietHoursEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_QUIET_ENABLED, enabled).apply()
    }

    fun getQuietStartHour(context: Context): Int = prefs(context).getInt(KEY_QUIET_START_HOUR, 22)
    fun getQuietStartMin(context: Context): Int = prefs(context).getInt(KEY_QUIET_START_MIN, 0)
    fun setQuietStartTime(context: Context, hour: Int, min: Int) {
        prefs(context).edit()
            .putInt(KEY_QUIET_START_HOUR, hour.coerceIn(0, 23))
            .putInt(KEY_QUIET_START_MIN, min.coerceIn(0, 59))
            .apply()
    }

    fun getQuietEndHour(context: Context): Int = prefs(context).getInt(KEY_QUIET_END_HOUR, 7)
    fun getQuietEndMin(context: Context): Int = prefs(context).getInt(KEY_QUIET_END_MIN, 0)
    fun setQuietEndTime(context: Context, hour: Int, min: Int) {
        prefs(context).edit()
            .putInt(KEY_QUIET_END_HOUR, hour.coerceIn(0, 23))
            .putInt(KEY_QUIET_END_MIN, min.coerceIn(0, 59))
            .apply()
    }

    fun getQuietVolume(context: Context): Int = prefs(context).getInt(KEY_QUIET_VOLUME, 30)
    fun setQuietVolume(context: Context, volume: Int) {
        prefs(context).edit().putInt(KEY_QUIET_VOLUME, volume.coerceIn(10, 100)).apply()
    }

    fun isInQuietHours(context: Context): Boolean {
        if (!isQuietHoursEnabled(context)) return false
        val cal = Calendar.getInstance()
        val now = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val start = getQuietStartHour(context) * 60 + getQuietStartMin(context)
        val end = getQuietEndHour(context) * 60 + getQuietEndMin(context)
        return if (start <= end) {
            now in start until end
        } else {
            now >= start || now < end
        }
    }

    fun exportToJson(context: Context): String {
        return JSONObject().apply {
            put(KEY_ENABLED, isEnabled(context))
            put(KEY_TARGET_PERCENT, getTargetPercent(context))
            put(KEY_SMS_PHONE, getSmsPhone(context))
            put(KEY_SMS_DELAY_MIN, getSmsDelayMinutes(context))
            put(KEY_VOICE_MESSAGE, getVoiceMessage(context))
            put(KEY_ALARM_VOLUME, getAlarmVolume(context))
            put(KEY_REPEAT_INTERVAL_SEC, getRepeatIntervalSeconds(context))
            put(KEY_MOTION_THRESHOLD, getMotionThreshold(context).toDouble())
            put(KEY_MAX_VOICE_REPEATS, getMaxVoiceRepeats(context))
            put(KEY_ALARM_SOUND_URI, getAlarmSoundUri(context))
            put(KEY_QUIET_ENABLED, isQuietHoursEnabled(context))
            put(KEY_QUIET_START_HOUR, getQuietStartHour(context))
            put(KEY_QUIET_START_MIN, getQuietStartMin(context))
            put(KEY_QUIET_END_HOUR, getQuietEndHour(context))
            put(KEY_QUIET_END_MIN, getQuietEndMin(context))
            put(KEY_QUIET_VOLUME, getQuietVolume(context))
        }.toString(2)
    }

    fun importFromJson(context: Context, json: String): Boolean {
        return try {
            val obj = JSONObject(json)
            val editor = prefs(context).edit()
            if (obj.has(KEY_ENABLED)) editor.putBoolean(KEY_ENABLED, obj.getBoolean(KEY_ENABLED))
            if (obj.has(KEY_TARGET_PERCENT)) editor.putInt(KEY_TARGET_PERCENT, obj.getInt(KEY_TARGET_PERCENT).coerceIn(10, 100))
            if (obj.has(KEY_SMS_PHONE)) editor.putString(KEY_SMS_PHONE, obj.getString(KEY_SMS_PHONE).trim())
            if (obj.has(KEY_SMS_DELAY_MIN)) editor.putInt(KEY_SMS_DELAY_MIN, obj.getInt(KEY_SMS_DELAY_MIN).coerceAtLeast(1))
            if (obj.has(KEY_VOICE_MESSAGE)) {
                editor.putString(KEY_VOICE_MESSAGE, obj.getString(KEY_VOICE_MESSAGE).trim().ifBlank { DEFAULT_VOICE_MESSAGE })
            }
            if (obj.has(KEY_ALARM_VOLUME)) editor.putInt(KEY_ALARM_VOLUME, obj.getInt(KEY_ALARM_VOLUME).coerceIn(10, 100))
            if (obj.has(KEY_REPEAT_INTERVAL_SEC)) editor.putInt(KEY_REPEAT_INTERVAL_SEC, obj.getInt(KEY_REPEAT_INTERVAL_SEC).coerceIn(2, 60))
            if (obj.has(KEY_MOTION_THRESHOLD)) editor.putFloat(KEY_MOTION_THRESHOLD, obj.getDouble(KEY_MOTION_THRESHOLD).toFloat().coerceIn(0.5f, 10.0f))
            if (obj.has(KEY_MAX_VOICE_REPEATS)) editor.putInt(KEY_MAX_VOICE_REPEATS, obj.getInt(KEY_MAX_VOICE_REPEATS).coerceIn(0, 20))
            if (obj.has(KEY_ALARM_SOUND_URI)) editor.putString(KEY_ALARM_SOUND_URI, obj.getString(KEY_ALARM_SOUND_URI).trim())
            if (obj.has(KEY_QUIET_ENABLED)) editor.putBoolean(KEY_QUIET_ENABLED, obj.getBoolean(KEY_QUIET_ENABLED))
            if (obj.has(KEY_QUIET_START_HOUR) && obj.has(KEY_QUIET_START_MIN)) {
                editor.putInt(KEY_QUIET_START_HOUR, obj.getInt(KEY_QUIET_START_HOUR).coerceIn(0, 23))
                editor.putInt(KEY_QUIET_START_MIN, obj.getInt(KEY_QUIET_START_MIN).coerceIn(0, 59))
            }
            if (obj.has(KEY_QUIET_END_HOUR) && obj.has(KEY_QUIET_END_MIN)) {
                editor.putInt(KEY_QUIET_END_HOUR, obj.getInt(KEY_QUIET_END_HOUR).coerceIn(0, 23))
                editor.putInt(KEY_QUIET_END_MIN, obj.getInt(KEY_QUIET_END_MIN).coerceIn(0, 59))
            }
            if (obj.has(KEY_QUIET_VOLUME)) editor.putInt(KEY_QUIET_VOLUME, obj.getInt(KEY_QUIET_VOLUME).coerceIn(10, 100))
            editor.apply()
            true
        } catch (_: Exception) {
            false
        }
    }
}
