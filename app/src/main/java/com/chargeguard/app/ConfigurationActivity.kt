package com.chargeguard.app

import android.app.TimePickerDialog
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.slider.Slider
import com.google.android.material.textfield.TextInputEditText
import java.util.Locale

class ConfigurationActivity : AppCompatActivity() {

    private lateinit var etVoiceMessage: TextInputEditText
    private lateinit var tvVolumeLabel: TextView
    private lateinit var sliderVolume: Slider
    private lateinit var etRepeatInterval: TextInputEditText
    private lateinit var etMotionThreshold: TextInputEditText
    private lateinit var etMaxRepeats: TextInputEditText
    private lateinit var tvSoundName: TextView
    private lateinit var switchQuietHours: MaterialSwitch
    private lateinit var btnQuietStart: MaterialButton
    private lateinit var btnQuietEnd: MaterialButton
    private lateinit var tvQuietVolumeLabel: TextView
    private lateinit var sliderQuietVolume: Slider

    private var selectedSoundUri: String = ""
    private var quietStartHour = 22
    private var quietStartMin = 0
    private var quietEndHour = 7
    private var quietEndMin = 0

    private val ringtoneLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val uri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            selectedSoundUri = uri?.toString() ?: ""
            updateSoundLabel()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_configuration)

        val toolbar = findViewById<MaterialToolbar>(R.id.toolbar)
        toolbar.setNavigationOnClickListener { finish() }

        etVoiceMessage = findViewById(R.id.etVoiceMessage)
        tvVolumeLabel = findViewById(R.id.tvVolumeLabel)
        sliderVolume = findViewById(R.id.sliderVolume)
        etRepeatInterval = findViewById(R.id.etRepeatInterval)
        etMotionThreshold = findViewById(R.id.etMotionThreshold)
        etMaxRepeats = findViewById(R.id.etMaxRepeats)
        tvSoundName = findViewById(R.id.tvSoundName)
        switchQuietHours = findViewById(R.id.switchQuietHours)
        btnQuietStart = findViewById(R.id.btnQuietStart)
        btnQuietEnd = findViewById(R.id.btnQuietEnd)
        tvQuietVolumeLabel = findViewById(R.id.tvQuietVolumeLabel)
        sliderQuietVolume = findViewById(R.id.sliderQuietVolume)

        etVoiceMessage.setText(Prefs.getVoiceMessage(this))
        val volume = Prefs.getAlarmVolume(this)
        sliderVolume.value = volume.toFloat()
        tvVolumeLabel.text = "Alarm Volume: $volume%"
        etRepeatInterval.setText(Prefs.getRepeatIntervalSeconds(this).toString())
        etMotionThreshold.setText(Prefs.getMotionThreshold(this).toString())
        etMaxRepeats.setText(Prefs.getMaxVoiceRepeats(this).toString())

        selectedSoundUri = Prefs.getAlarmSoundUri(this)
        updateSoundLabel()

        switchQuietHours.isChecked = Prefs.isQuietHoursEnabled(this)
        quietStartHour = Prefs.getQuietStartHour(this)
        quietStartMin = Prefs.getQuietStartMin(this)
        quietEndHour = Prefs.getQuietEndHour(this)
        quietEndMin = Prefs.getQuietEndMin(this)
        updateQuietTimeButtons()

        val quietVol = Prefs.getQuietVolume(this)
        sliderQuietVolume.value = quietVol.toFloat()
        tvQuietVolumeLabel.text = "Quiet Volume: $quietVol%"

        sliderVolume.addOnChangeListener { _, value, _ ->
            tvVolumeLabel.text = "Alarm Volume: ${value.toInt()}%"
        }

        sliderQuietVolume.addOnChangeListener { _, value, _ ->
            tvQuietVolumeLabel.text = "Quiet Volume: ${value.toInt()}%"
        }

        findViewById<MaterialButton>(R.id.btnPickSound).setOnClickListener {
            val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM or RingtoneManager.TYPE_RINGTONE)
                putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Select Alarm Sound")
                putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                if (selectedSoundUri.isNotBlank()) {
                    putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(selectedSoundUri))
                }
            }
            ringtoneLauncher.launch(intent)
        }

        findViewById<MaterialButton>(R.id.btnResetSound).setOnClickListener {
            selectedSoundUri = ""
            updateSoundLabel()
        }

        btnQuietStart.setOnClickListener {
            TimePickerDialog(this, { _, hour, min ->
                quietStartHour = hour
                quietStartMin = min
                updateQuietTimeButtons()
            }, quietStartHour, quietStartMin, true).show()
        }

        btnQuietEnd.setOnClickListener {
            TimePickerDialog(this, { _, hour, min ->
                quietEndHour = hour
                quietEndMin = min
                updateQuietTimeButtons()
            }, quietEndHour, quietEndMin, true).show()
        }

        findViewById<MaterialButton>(R.id.btnSaveConfig).setOnClickListener {
            Prefs.setVoiceMessage(this, etVoiceMessage.text?.toString().orEmpty())
            Prefs.setAlarmVolume(this, sliderVolume.value.toInt())
            val interval = etRepeatInterval.text?.toString()?.toIntOrNull() ?: 6
            val threshold = etMotionThreshold.text?.toString()?.toFloatOrNull() ?: 1.8f
            val maxRepeats = etMaxRepeats.text?.toString()?.toIntOrNull() ?: 0
            Prefs.setRepeatIntervalSeconds(this, interval)
            Prefs.setMotionThreshold(this, threshold)
            Prefs.setMaxVoiceRepeats(this, maxRepeats)
            Prefs.setAlarmSoundUri(this, selectedSoundUri)
            Prefs.setQuietHoursEnabled(this, switchQuietHours.isChecked)
            Prefs.setQuietStartTime(this, quietStartHour, quietStartMin)
            Prefs.setQuietEndTime(this, quietEndHour, quietEndMin)
            Prefs.setQuietVolume(this, sliderQuietVolume.value.toInt())
            Toast.makeText(this, "Configuration saved", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    private fun updateSoundLabel() {
        val label = if (selectedSoundUri.isBlank()) {
            "Default"
        } else {
            try {
                RingtoneManager.getRingtone(this, Uri.parse(selectedSoundUri))?.getTitle(this) ?: "Custom"
            } catch (_: Exception) {
                "Custom"
            }
        }
        tvSoundName.text = "Alarm Sound: $label"
    }

    private fun updateQuietTimeButtons() {
        btnQuietStart.text = String.format(Locale.US, "Start: %02d:%02d", quietStartHour, quietStartMin)
        btnQuietEnd.text = String.format(Locale.US, "End: %02d:%02d", quietEndHour, quietEndMin)
    }
}
