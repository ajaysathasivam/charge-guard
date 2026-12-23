package com.chargeguard.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.telephony.SmsManager
import androidx.core.app.NotificationCompat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.sqrt

class ChargeGuardService : Service(), SensorEventListener, TextToSpeech.OnInitListener {

    companion object {
        private const val CHANNEL_ID = "charge_guard_channel"
        private const val NOTIFICATION_ID = 1001
        const val ACTION_TEST_ALERT = "com.chargeguard.app.ACTION_TEST_ALERT"
        const val ACTION_STOP_ALERT = "com.chargeguard.app.ACTION_STOP_ALERT"
        @Volatile
        var isTestRunning: Boolean = false
    }

    private val handler = Handler(Looper.getMainLooper())
    private var mediaPlayer: MediaPlayer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var sensorManager: SensorManager? = null
    private var accelerometer: Sensor? = null

    private var alarmTriggered = false
    private var testMode = false
    private var smsSent = false
    private var lastSpokenMs = 0L
    private var spokenCount = 0
    private var lastNotifiedText: String? = null
    private var cachedIntervalMs = 0L
    private var cachedMotionThreshold = 0f
    private var cachedMaxRepeats = 0
    private var smsRunnable: Runnable? = null

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != Intent.ACTION_BATTERY_CHANGED) return

            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL

            if (level < 0 || scale <= 0) return
            val percent = (level * 100) / scale
            val target = Prefs.getTargetPercent(this@ChargeGuardService)

            if (!isCharging && !testMode) {
                stopSelf()
                return
            }

            if (Prefs.isBypassOnce(this@ChargeGuardService)) {
                if (alarmTriggered) {
                    stopAlert()
                    alarmTriggered = false
                }
                updateNotification("Bypassed for this charge ($percent%)")
                return
            }

            if (percent >= target && !alarmTriggered) {
                triggerAlert(percent)
            } else if (!alarmTriggered) {
                updateNotification("Charging — $percent% (alert at $target%)")
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildNotification("Monitoring battery while charging..."))

        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_ALERT -> {
                if (!testMode) {
                    Prefs.setBypassOnce(this, true)
                }
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_TEST_ALERT -> {
                testMode = true
                isTestRunning = true
                if (!alarmTriggered) {
                    triggerAlert(Prefs.getTargetPercent(this))
                }
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        isTestRunning = false
        unregisterReceiverSafe()
        stopAlert()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val result = tts?.setLanguage(Locale.US)
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts?.language = Locale.getDefault()
            }
            tts?.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            ttsReady = true
            if (testMode && alarmTriggered && lastSpokenMs == 0L) {
                lastSpokenMs = System.currentTimeMillis()
                speakGuidance()
            }
        }
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (!alarmTriggered || event.sensor.type != Sensor.TYPE_ACCELEROMETER) return
        val x = event.values[0]
        val y = event.values[1]
        val z = event.values[2]
        val magnitude = sqrt(x * x + y * y + z * z)
        val delta = abs(magnitude - SensorManager.GRAVITY_EARTH)

        val now = System.currentTimeMillis()
        val underLimit = cachedMaxRepeats == 0 || spokenCount < cachedMaxRepeats
        if (!underLimit) {
            sensorManager?.unregisterListener(this)
            return
        }
        if (delta > cachedMotionThreshold && now - lastSpokenMs > cachedIntervalMs) {
            lastSpokenMs = now
            speakGuidance()
            if (cachedMaxRepeats > 0 && spokenCount >= cachedMaxRepeats) {
                sensorManager?.unregisterListener(this)
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun triggerAlert(percent: Int) {
        alarmTriggered = true
        cachedIntervalMs = Prefs.getRepeatIntervalSeconds(this) * 1000L
        cachedMotionThreshold = Prefs.getMotionThreshold(this)
        cachedMaxRepeats = Prefs.getMaxVoiceRepeats(this)
        updateNotification("Reached $percent%! Please unplug the charger.")
        startAlarmSound()
        if (tts == null) {
            tts = TextToSpeech(this, this)
        } else if (testMode && ttsReady) {
            lastSpokenMs = System.currentTimeMillis()
            speakGuidance()
        }
        accelerometer?.let {
            sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
        }
        scheduleBackupSms(percent)
    }

    private fun startAlarmSound() {
        if (mediaPlayer != null) return
        val savedUri = Prefs.getAlarmSoundUri(this)
        val fallbackUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val alarmUri = if (savedUri.isNotBlank()) Uri.parse(savedUri) else fallbackUri
        if (alarmUri == null) return

        val volumePercent = if (Prefs.isInQuietHours(this)) {
            Prefs.getQuietVolume(this)
        } else {
            Prefs.getAlarmVolume(this)
        }
        val volume = volumePercent / 100f
        val player = MediaPlayer()
        try {
            player.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            try {
                player.setDataSource(this@ChargeGuardService, alarmUri)
            } catch (_: Exception) {
                if (fallbackUri == null || fallbackUri == alarmUri) throw Exception("No playable alarm URI")
                player.reset()
                player.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                player.setDataSource(this@ChargeGuardService, fallbackUri)
            }
            player.isLooping = true
            player.setVolume(volume, volume)
            player.setOnPreparedListener { mp ->
                if (mediaPlayer === mp) {
                    mp.start()
                }
            }
            player.setOnErrorListener { mp, _, _ ->
                if (mediaPlayer === mp) {
                    mediaPlayer = null
                }
                mp.release()
                true
            }
            mediaPlayer = player
            player.prepareAsync()
        } catch (_: Exception) {
            player.release()
            mediaPlayer = null
        }
    }

    private fun speakGuidance() {
        if (!ttsReady) return
        val message = Prefs.getVoiceMessage(this)
        val volumePercent = if (Prefs.isInQuietHours(this)) {
            Prefs.getQuietVolume(this)
        } else {
            Prefs.getAlarmVolume(this)
        }
        val params = android.os.Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volumePercent / 100f)
        }
        tts?.speak(
            message,
            TextToSpeech.QUEUE_FLUSH,
            params,
            "charge_guard_guidance"
        )
        spokenCount++
    }

    private fun scheduleBackupSms(percent: Int) {
        val phone = Prefs.getSmsPhone(this)
        if (phone.isBlank() || smsSent) return

        val delayMs = Prefs.getSmsDelayMinutes(this) * 60_000L
        smsRunnable = Runnable {
            sendBackupSms(phone, percent)
        }
        handler.postDelayed(smsRunnable!!, delayMs)
    }

    @Suppress("DEPRECATION")
    private fun sendBackupSms(phone: String, percent: Int) {
        if (smsSent) return
        try {
            val smsManager = getSystemService(SmsManager::class.java) ?: SmsManager.getDefault()
            smsManager.sendTextMessage(
                phone,
                null,
                "Charge Guard Alert: Phone is still plugged in at $percent%. Please unplug the charger.",
                null,
                null
            )
            smsSent = true
            updateNotification("Alert SMS sent to $phone")
        } catch (_: SecurityException) {
            updateNotification("SMS permission missing — could not notify $phone")
        } catch (_: Exception) {
            updateNotification("Failed to send SMS to $phone")
        }
    }

    private fun stopAlert() {
        smsRunnable?.let { handler.removeCallbacks(it) }
        smsRunnable = null
        sensorManager?.unregisterListener(this)
        mediaPlayer?.run {
            if (isPlaying) stop()
            release()
        }
        mediaPlayer = null
        tts?.stop()
        tts?.shutdown()
        tts = null
        ttsReady = false
    }

    private fun unregisterReceiverSafe() {
        try {
            unregisterReceiver(batteryReceiver)
        } catch (_: IllegalArgumentException) {
            // Already unregistered
        }
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Charge Guard Monitoring",
            NotificationManager.IMPORTANCE_LOW
        )
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(text: String): Notification {
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Charge Guard")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_lock_idle_charging)
            .setOngoing(true)

        if (alarmTriggered) {
            val stopIntent = Intent(this, ChargeGuardService::class.java).apply {
                action = ACTION_STOP_ALERT
            }
            val stopPendingIntent = PendingIntent.getService(
                this,
                0,
                stopIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(android.R.drawable.ic_media_pause, "Stop", stopPendingIntent)
        }

        return builder.build()
    }

    private fun updateNotification(text: String) {
        if (text == lastNotifiedText) return
        lastNotifiedText = text
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, buildNotification(text))
    }
}
