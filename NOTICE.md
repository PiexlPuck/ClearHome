# Copyright & Attribution Notice

**ClearHome** (`com.clearhome.launcher`) is free and open-source software licensed under the **GNU General Public License v3.0 (GPL-3.0)**. See [LICENSE](LICENSE) for the full verbatim license text.

## Copyright
- Copyright (C) 2026 Senioren Launcher Contributors (original project: https://github.com/cma58/senioren-launcher)
- Copyright (C) 2026 ClearHome Contributors / PiexlPuck (modifications and rebranding: https://github.com/PiexlPuck/senioren-launcher)

## Summary of Modifications in ClearHome
ClearHome is a modified derivative work based on `cma58/senioren-launcher` (GPL-3.0). Key modifications include:
- Rebranded as **ClearHome** (`com.clearhome.launcher`) with English (`en`) as the default language.
- Full English localization (`values-en/strings.xml`, `values-en/strings_ui.xml`) and first-launch language picker in the setup wizard.
- Security hardening (salted SHA-256 PIN hashing, SMS caregiver authentication hardening, HTTPS-only and SHA-256-verified self-updater, intent guards, disabled cloud backup for sensitive local data).
- Adaptive layout and scaling fixes for large screens and large text sizes, plus full runtime/system/default-app permission setup for both caregiver and self-setup paths.
