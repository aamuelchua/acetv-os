# ACE TV OS — Apple Home TV-Style Custom Launcher for Android TV

A custom Android TV Home Screen (**ACE TV OS**) designed for Sony Bravia Android TVs (such as the **SONY KD-55X9500H**), paired with a **Companion Web App** served directly by the TV over your local network.

## Repository Structure

```text
smart-tv-home-app/
├── acetv-os/          # Native Android TV Launcher (Kotlin + Jetpack Compose + Embedded HTTP Server)
├── web-frontend/      # Companion Web App (React + Vite + TypeScript + Tailwind CSS)
└── scripts/
    └── deploy-tv.sh   # Build web-frontend -> bundle into APK -> ADB sideload to TV
```

## Features

- **Apple Home TV / tvOS Liquid Glass UI**
  - **3 Customizable Layout Presets per Profile:**
    - `Classic Forecast (Right)` — Top-left TV/Profile badge, top-right clock + date + Open-Meteo 7-day glass forecast card, bottom Liquid Glass dock.
    - `Apple Lock Screen (Left)` — Large ultra-light left-aligned clock & inline weather, top-right circular quick action buttons, pop-out glass dock.
    - `Smart Home Split` — Clock & weather paired with a frosted Apple Calendar, Reminders & Birthdays card.
  - **5 Glass Themes:** Liquid Glass Dark, Liquid Glass Frost, Midnight OLED, Desert Sunset, Alpine Mist.
- **Full Remote Control Compatibility**
  - Smooth D-pad focus elevation & pop-out animations across every tile, pill, and overlay.
  - Dedicated TV remote shortcuts: `INPUT` opens HDMI switcher, `MENU` / `SETTINGS` opens Control Center, `BACK` dismisses overlays, any key wakes Screensaver.
- **Easy HDMI & TV Inputs Visibility**
  - Live `TvInputManager` enumeration for HDMI 1–4 & Live TV inputs.
  - Quick Inputs strip right on the home screen + dedicated HDMI tile in the dock + friendly custom labels (e.g., `PlayStation 5`, `Mac Studio`, `Sony HT-A9`).
- **Ambient 4K Screensaver**
  - Smooth crossfade + optional Ken Burns slow pan/zoom, photo caption/location, floating clock & weather, configurable idle timeout, and instant wake.
- **User Profiles & Apple iCloud Integration**
  - Multiple family profiles ("Who's Watching?") with individual themes, layouts, docks, wallpapers, and weather cities.
  - **Apple Calendar (CalDAV + WebCal `.ics`)**, **Apple Reminders (CalDAV)**, and **Apple Contacts (CardDAV)** integration via Apple App-Specific Passwords (stored locally on the TV).
  - One-click "Create TV Profile from Apple Contact" in the Companion Web App.
- **TV-Hosted Companion Web App (`http://<TV-IP>:8080`)**
  - Embedded NanoHTTPD server inside `acetv-os` serves `web-frontend/` directly from the TV (plus mDNS advertisement and a scannable QR code in Control Center).
  - Drag-and-drop 4K photo uploads, profile/theme editor, dock app manager, HDMI input renamer, iCloud sync, and Wi-Fi remote control.

## Quick Start

### 1. Preview Companion Web App Locally
```bash
cd web-frontend
npm install
npm run dev
```
*(Automatically runs in Local Preview Mode if the TV isn't reachable yet.)*

### 2. Build & Deploy to Your Sony Bravia TV
First, enable **Developer Options → Network / USB Debugging** on your Sony TV:
1. Go to **Settings → Device Preferences → About** and click **Build** 7 times.
2. Go to **Settings → Device Preferences → Developer Options → USB debugging / Network debugging → ON**.

Then run:
```bash
chmod +x scripts/deploy-tv.sh
./scripts/deploy-tv.sh 192.168.53.225
```

### 3. Set ACE TV OS as Your Default Home Screen (Optional)
After verifying ACE TV OS launches smoothly, you can make the TV's **Home** button open ACE TV OS by default:
```bash
adb connect 192.168.53.225:5555
adb shell pm disable-user --user 0 com.google.android.tvlauncher
```
*(To restore the stock Google TV home screen at any time: `adb shell pm enable com.google.android.tvlauncher`.)*
