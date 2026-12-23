# Charge Guard (Stop-80-Phone)

A lightweight Android app that prevents battery overcharging by monitoring charge levels, playing smart unplug alerts, and notifying a backup contact if the phone stays plugged in too long.

## The Problem

Leaving a phone plugged in overnight at 100% degrades battery health over time. Charge Guard helps users (especially seniors) remember to unplug their charger at a healthy limit—like 80%.

## Core Features

- **Battery Limit Monitor:** Tracks battery percentage while charging and triggers an alert at a configurable target (e.g., 80%).
- **Custom Alarm & Voice Guidance:** Plays a distinct alert sound (non-blocking `MediaPlayer.prepareAsync()`) and uses Android Text-to-Speech (TTS) to give clear spoken instructions (*"Please unplug the charger"*), triggered when the phone is picked up or moved.
- **Auto-Stop on Unplug:** Automatically silences the alarm and stops the foreground service as soon as the charger is disconnected.
- **Escalation & SMS Backup:** Sends an SMS to a backup phone number if the device remains connected past the configured delay.
- **One-Tap Bypass:** Includes a simple option to allow a full 100% charge when needed (e.g., for travel).
- **Quiet Hours:** Configurable time window and lowered alarm volume for nighttime charging.
- **Export / Import Settings:** Exports and restores all configuration values as JSON (including the backup SMS phone number; excludes the temporary `bypass_once` flag).
- **Adaptive & Material You Icon:** Vector shield + lightning bolt launcher icon with Android 13+ monochrome themed icon support.

## Optimizations

- **Minimal Background Footprint:** Service runs **only** while charging (`0%` usage when unplugged) and resumes automatically on `ACTION_POWER_CONNECTED` or `ACTION_BOOT_COMPLETED`.
- **Lazy `TextToSpeech`:** Initialized only when the target percentage is reached and shut down immediately when the alert stops.
- **Deduplicated Notifications:** Only updates the foreground notification when the text actually changes.
- **Cached Sensor Settings & Auto-Unregister:** Preferences are cached before listening to the accelerometer, and the listener unregisters once `maxVoiceRepeats` is reached.
- **Release Build Shrinking:** R8 code shrinking (`isMinifyEnabled = true`) and resource shrinking (`isShrinkResources = true`) are enabled for release builds. The dev test alert button is gated behind `BuildConfig.DEBUG` and automatically hidden in release builds.

## Tech Stack

- **Platform:** Android (Native Kotlin, `minSdk 26`, `targetSdk 34`)
- **Application ID / Package:** `com.chargeguard.app`
- **Target Devices:** Xiaomi (MIUI / HyperOS) first, compatible with Android 8.0+ devices
- **Key APIs:** `ForegroundService`, `BatteryManager`, `SensorManager`, `TextToSpeech`, `SmsManager`, `MediaPlayer`

## Building with Docker Compose

Build a **Debug** APK:

```bash
docker compose run --rm android-builder gradle assembleDebug
```

Build a **Release** APK (R8 optimized, dev test button hidden):

```bash
docker compose run --rm android-builder gradle assembleRelease
```

Outputs:
- Debug: `app/build/outputs/apk/debug/app-debug.apk`
- Release: `app/build/outputs/apk/release/ChargeGuard-v0.1.0.apk`

> Note: The release APK is unsigned. Sign it with your own keystore (e.g., `apksigner`) before installing on a device.

## Xiaomi / MIUI / HyperOS Setup Tip

Aggressive OEM battery savers may block background broadcasts after swiping the app away. To keep auto-wake working reliably:
1. Enable **Autostart** for Charge Guard.
2. Set **Battery saver** to **No restrictions**.

## Project Notes

See [idea.md](idea.md) for original design notes, constraints, and future ideas.
