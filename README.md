# S10 Rear LED

Control the hidden **MAX86915** optical RGB + IR LEDs on the back of a **Samsung Galaxy S10** — without root — styled in authentic **One UI 4.1** (Dark & Light mode).

> *Fully vibecoded using Google's Gemini 4 Neon*

## Screenshots
| Home | Notifications LED | Custom Patterns | Settings | Sensor Monitor |
| :---: | :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/home.png" width="175" alt="Home" /> | <img src="docs/screenshots/notifications.png" width="175" alt="Notifications LED" /> | <img src="docs/screenshots/pattern-editor.png" width="175" alt="Custom Patterns" /> | <img src="docs/screenshots/settings.jpg" width="175" alt="Settings" /> | <img src="docs/screenshots/sensor-monitor.png" width="175" alt="Sensor Monitor" /> |

## Features
- **Manual LED Control:** Toggle Red (`65572`), Green (`65573`), Blue (`65574`), and IR (`65571`) individually or combine them for Yellow, Cyan, Magenta, and White — with a persistent active-LED notification and quick **Turn off** action.
- **Effects:** Police strobe, 7-color Rainbow cycle, custom-color Strobe, and **Music-Reactive** beat mode (internal audio Visualizer + mic fallback).
- **Per-App Rear Notification LED:** Blink or shine a solid color for a custom duration when notifications arrive from specific apps.
- **Custom Keyword & Caller Patterns:** Trigger custom multi-step LED sequences (up to 12 steps with per-step color & duration) for specific apps, all apps, keywords, or incoming callers — with a One UI multi-app checklist picker, long-press multi-select delete, and per-pattern **Bypass DND & Quiet hours**.
- **Recording Indicator (REC Tally Light):** Automatically blinks the rear Red LED like a camcorder REC light whenever you're recording video (detects active camera + microphone with zero root).
- **Charging Indicator:** 3-second solid status glow on plug-in and upon reaching **85%** (`Red <15%`, `Yellow 15–84%`, `Green ≥85%`, respects DND & Quiet hours).
- **Global Settings & Backup:** Configure **Only when screen is off**, **Only when face down**, **Respect Do Not Disturb**, **Quiet hours** schedule, and **Export / Import JSON** settings backup.
- **Sensor Monitor:** On-demand **Heart Rate (BPM)**, estimated **Blood Oxygen (SpO₂ %)** via optical Red + IR ratio-of-ratios *(not for medical use)*, and live raw MAX86915 optical channel readings.
- **One UI 4.1 UI:** Collapsing reachability headers, OLED black Dark Mode + Light Mode, bulky One UI 4.1 switches, Quick Settings circle LED tiles, compact pill buttons, 4-dot loader, and native press ripples.

## Requirements
- Samsung Galaxy S10 (`SM-G973F` or compatible MAX86915 device)
- `BODY_SENSORS` permission (prompted on launch)
- Notification Access (for Rear Notification LED)
- Recommended: Set Battery to **Unrestricted** so One UI doesn't sleep the notification listener.

## Building from Source
Requires Android SDK (`build-tools\36.1.0`, `platforms\android-34`) and JDK (e.g. Android Studio JBR):
```powershell
.\build.ps1
```
