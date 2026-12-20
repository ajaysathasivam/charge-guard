# Stop-80-Phone — Charge Limit & Smart Unplug Alert

## Problem
Leaving a phone plugged in overnight (for many hours at 100%) degrades battery health over time. My mom often leaves her phone charging overnight or for long durations without unplugging it.

## Proposed Solution
Build a lightweight Android app (or background service) that runs on my mom's phone to prevent overcharging and guide her to unplug the charger.

### Core Features
1. **Battery Limit Check**
   - Monitor battery percentage while charging.
   - Trigger an alert when the battery reaches a configurable target (e.g., 80%).
2. **Custom Alarm / Music**
   - Play a distinct sound/music when the target percentage is reached so it's noticeable.
3. **Motion / Gyroscope Detection & Voice/Audio Guidance**
   - Detect when someone picks up or moves the phone using the accelerometer/gyroscope.
   - Play a clear spoken or custom audio prompt (e.g., *"This is not a normal ringtone — please unplug the charger!"*) so she immediately understands what to do instead of thinking it's a call or alarm.
4. **Remote Notification (SMS)**
   - Send an SMS to another phone (e.g., mine) if the phone stays plugged in at/above the limit for too long, so someone else can remind her or unplug it.

## Ideas for Improvement
- **Smart Overnight / Quiet Hours:** Option to gently alert or delay loud alarms during sleeping hours, or escalate volume gradually.
- **Unplug Confirmation:** Automatically stop the alarm/guidance as soon as the charger is disconnected (`ACTION_POWER_DISCONNECTED`).
- **Escalation Timer:**
  - At 80%: play gentle chime / voice prompt.
  - After 5–10 minutes still plugged in: louder alarm.
  - After 15–30 minutes still plugged in: send SMS to the backup phone.
- **One-Tap Snooze / Bypass:** Allow a "Charge to 100% today" button for days when she needs full battery (e.g., travel).
- **Simple, Senior-Friendly UI:** Big toggle switch, clear status ("Charging — will alert at 80%"), and minimal settings.
- **Hardware Alternative (Optional):** A smart plug controlled by the app (via local Wi-Fi/API) could physically cut power at 80% without waking anyone up.

## Decisions & Constraints
- **Target Devices:** Xiaomi (MIUI/HyperOS) first, compatible with all Android phones. *(Note: Xiaomi requires enabling "Autostart" and disabling battery optimization so the background service isn't killed.)*
- **Overnight / Wake-up:** Will use a configurable limit and wake-up call rule.
- **Notifications:** Reliable delivery is top priority — **SMS first** (works on any device without internet), with optional cheaper/internet-based fallbacks later.
- **Voice Guidance:** Use Android's built-in **Text-to-Speech (Google TTS)** so no extra audio files are needed.
- **Architecture Goal:** Small app size, minimal battery consumption, daemon-like background reliability.

## Tech Stack Options (Low Battery & Daemon-Like)
1. **Native Android (Kotlin) — Recommended**
   - Uses a lightweight `ForegroundService` (only active while charging, triggered by `ACTION_POWER_CONNECTED` / `BatteryManager`) so it uses **near-zero battery** when unplugged.
   - Direct access to `SensorManager` (gyro/accelerometer), `TextToSpeech`, `SmsManager`, and `MediaPlayer`.
   - Smallest APK size (~2–4 MB) and best compatibility across Xiaomi & all Android devices.
2. **Tasker / MacroDroid (No-Code / Rapid Prototype)**
   - Great for testing the logic on your mom's Xiaomi phone in 15 minutes before writing a full app.
3. **Termux + Python/Bash**
   - Possible, but harder to keep alive on Xiaomi and less reliable for SMS/TTS/sensors than native Kotlin.
