# ClearHome (v2.1.0)

[![Open Source Love](https://badges.frapsoft.com/os/v1/open-source.svg?v=103)](https://github.com/PiexlPuck/ClearHome)
[![License: GPL-3.0](https://img.shields.io/badge/License-GPL%20v3-blue.svg)](LICENSE)
[![Privacy](https://img.shields.io/badge/Privacy-100%25-brightgreen.svg)](PRIVACY.md)
[![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-green.svg)](https://developer.android.com)

**ClearHome** is a clear, accessible, privacy-first Android launcher designed for seniors and anyone who wants a simple, readable, safe smartphone home screen.

100% Free & Open Source under **GNU GPL-3.0** — no ads, no trackers, no proprietary cloud lock-in.

---

## Key Features

### Clear & Adaptive Home Screen
- **First-Launch Language Selection:** Choose between **English** (default) and **Dutch** right at the start of setup, or switch anytime in Settings.
- **Flexible Layouts:** Choose between 1x1 (Massive), 2x3 (Large), or 3x4 (Compact) grids with adaptive tile sizing and page indicators.
- **Accessible Text & Contrast:** Scales cleanly across screen sizes and large font settings, with **Warm Light** (default), **Classic Dark**, and **High Contrast** themes.
- **One-Tap Speed Dial:** Dedicated Speed Dial home tab with customizable photo/icon contact tiles for instant calling.
- **PIN-Protected Settings:** Settings can be locked with a salted SHA-256 hashed caregiver PIN to prevent accidental changes.

### Emergency & Active Safety
- **One-Tap SOS:** Prominent SOS button with countdown before calling emergency contacts and sending GPS coordinates via SMS.
- **Fall Detection:** Uses device motion sensors to detect hard impacts and alert trusted contacts.
- **Hands-Free Intercom Mode:** Automatically enables speakerphone during SOS calls.
- **Battery & Charging Alerts:** Automated SMS alerts when battery drops low.

### Health, Weather & Everyday Essentials
- **Visual Medication Reminders:** Reminders with medication photos, refill tracking, and missed-dose caregiver alerts.
- **Local Weather & Safety Advice:** Traffic-light outdoor safety advice with privacy-preserving rounded coordinates.
- **Built-in Essentials:** Large-button Phone (with `000` Australian emergency quick dial for English users), Messages, Contacts, Camera, Magnifier, Flashlight, Alarms, Calendar, Notes, and Steps.
- **Offline Caregiver SMS Commands:** Trusted SOS contacts can request location, trigger a loud finder alarm, or send full-screen read-aloud messages via SMS.

---

## Privacy & Security
- All contacts, medications, notes, and emergency info stay locally on the device (`allowBackup="false"`).
- No analytics, advertising, or third-party tracking SDKs.
- Auto-updates check `PiexlPuck/ClearHome` over HTTPS with SHA-256 and signature verification.
- See [PRIVACY.md](PRIVACY.md) for full details.

---

## Downloads
Prebuilt APKs and SHA-256 checksums are published under [GitHub Releases](https://github.com/PiexlPuck/ClearHome/releases).

See [RELEASING.md](RELEASING.md) for how ClearHome is tested, built into an APK, and released to GitHub.

---

## License & Attribution
ClearHome is licensed under the **GNU General Public License v3.0 (GPL-3.0)** — see [LICENSE](LICENSE) and [NOTICE.md](NOTICE.md).

ClearHome is a modified fork originally based on [Senioren Launcher](https://github.com/cma58/senioren-launcher) (Copyright (C) 2026 Senioren Launcher Contributors, licensed under GPL-3.0).
