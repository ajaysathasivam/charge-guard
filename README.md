# Charge Guard (Stop-80-Phone)

A lightweight Android app that prevents battery overcharging by monitoring charge levels, playing smart unplug alerts, and notifying a backup contact if the phone stays plugged in too long.

## The Problem

Leaving a phone plugged in overnight at 100% degrades battery health over time. Charge Guard helps users (especially seniors) remember to unplug their charger at a healthy limit—like 80%.

## Core Features

- **Battery Limit Monitor:** Tracks battery percentage while charging and triggers an alert at a configurable target (e.g., 80%).
- **Custom Alarm & Voice Guidance:** Plays a distinct alert sound and uses Android Text-to-Speech (TTS) to give clear spoken instructions (*"Please unplug the charger"*), triggered when the phone is picked up or moved.
- **Auto-Stop on Unplug:** Automatically silences the alarm as soon as the charger is disconnected.
- **Escalation & SMS Backup:** Escalates alerts if left plugged in, and sends an SMS to a backup phone number if the device remains connected for too long.
- **One-Tap Bypass:** Includes a simple option to allow a full 100% charge when needed (e.g., for travel).

## Tech Stack

- **Platform:** Android (Native Kotlin)
- **Target Devices:** Xiaomi (MIUI / HyperOS) first, compatible with all Android devices
- **Key APIs:** `ForegroundService` (active only while charging), `BatteryManager`, `SensorManager`, `TextToSpeech`, `SmsManager`

## Project Status

Planning / Early Development — see [idea.md](idea.md) for full notes, constraints, and improvement ideas.
