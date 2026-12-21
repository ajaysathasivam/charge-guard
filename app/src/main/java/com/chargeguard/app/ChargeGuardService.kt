package com.chargeguard.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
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
        private const val MOTION_THRESHOLD = 1.8f
    }

    private val handler = Handler(Looper.getMainLooper())
    private var mediaPlayer: MediaPlayer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var sensorManager: SensorManager? = null
    private var accelerometer: Sensor? = null

    private var alarmTriggered = false
    private var smsSent = false
    private var lastSpokenMs = 0L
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

            if (!isCharging) {
                stopSelf()
                return
            }

            if (Prefs.isBypassOnce(this@ChargeGuardService)) {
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
        tts = TextToSpeech(this, this)

        registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        unregisterReceiverSafe()
        stopAlert()
        tts?.shutdown()
        tts = null
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale.US
            ttsReady = true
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
        if (delta > MOTION_THRESHOLD && now - lastSpokenMs > 6000L) {
            lastSpokenMs = now
            speakGuidance()
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun triggerAlert(percent: Int) {
        alarmTriggered = true
        updateNotification("Reached $percent%! Please unplug the charger.")
        startAlarmSound()
        accelerometer?.let {
            sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
        }
        scheduleBackupSms(percent)
    }

    private fun startAlarmSound() {
        if (mediaPlayer != null) return
        val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

        mediaPlayer = MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            setDataSource(this@ChargeGuardService, alarmUri)
            isLooping = true
            prepare()
            start()
        }
    }

    private fun speakGuidance() {
        if (!ttsReady) return
        tts?.speak(
            "This is not a normal ringtone. Please unplug the charger.",
            TextToSpeech.QUEUE_FLUSH,
            null,
            "charge_guard_guidance"
        )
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
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Charge Guard")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_lock_idle_charging)
            .setOngoing(true)
            .build()
    }

    private fun updateNotification(text: String) {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, buildNotification(text))
    }
}
