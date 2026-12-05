# Privacy Policy — ClearHome (v1.0.0)

## Summary
ClearHome is designed with a **Privacy by Design** approach. We operate **no external backend servers** and collect **no analytics, ads, or user profiles**.

- **No analytics or trackers:** We do not track how you use the app.
- **No advertising:** The app contains no ads or commercial tracking SDKs.
- **No cloud backup of sensitive data:** Android cloud backup (`allowBackup="false"`) and device-to-device data extraction are disabled for your local database (contacts, medications, emergency medical info) and hashed admin PIN.
- **No data sales:** Data is never shared with commercial third parties.
- **Open Source (GPL-3.0):** The full source code is publicly verifiable on GitHub.

## Data Minimization & External Services (HTTPS)
ClearHome only connects to the internet for explicit user-facing features, using HTTPS:
1. **Weather & Safety Advice (`api.open-meteo.com`):** GPS coordinates are rounded to 2 decimal places (~1.1 km city-level accuracy) before sending so your exact home address is never shared.
2. **Security Updates (`api.github.com`):** Checks for official releases at `PiexlPuck/senioren-launcher` over HTTPS and verifies package name, version, SHA-256 digest, and signing certificate before installing.
3. **Internet Radio (`radio-browser.info` & public station streams):** Only used when you search for or play radio stations.

## External Communication (SMS)
Remote caregiver commands only respond to trusted SOS contacts that you explicitly configure (with country-code-aware E.164 phone matching). Sensitive codes such as `#PIN` are masked in the SMS inbox and stored locally using a salted SHA-256 hash.

## Your Rights & Data Deletion
All personal data stays locally on your device. You have full control and can permanently erase all data at any time by clearing the app's storage in Android Settings or uninstalling ClearHome.

---
*ClearHome is free and open-source software (GPL-3.0), based on [Senioren Launcher](https://github.com/cma58/senioren-launcher).*
