# Testing, Building APKs, and Releasing ClearHome

This document explains how **ClearHome** (`com.clearhome.launcher`) is tested, packaged into an `.apk`, and published to [PiexlPuck/ClearHome](https://github.com/PiexlPuck/ClearHome).

---

## 1. How We Test

### A. Static Resource & Code Checks (Windows / PowerShell)
Before every commit and build, run this check from the repo root to verify XML validity, Dutch/English 1:1 key parity, apostrophe escaping (`\'`), and that every `R.string.*` reference in Kotlin exists in XML:

```powershell
$nl = @(); $en = @()
Get-ChildItem "app\src\main\res\values\*.xml" | ForEach-Object {
    [xml]$x = Get-Content $_.FullName -Raw -Encoding UTF8
    $x.resources.string | ForEach-Object {
        $nl += $_.name
        if ($_.InnerText -match "(?<!\\)'") { Write-Output "UNESCAPED NL: $($_.name)" }
    }
}
Get-ChildItem "app\src\main\res\values-en\*.xml" | ForEach-Object {
    [xml]$x = Get-Content $_.FullName -Raw -Encoding UTF8
    $x.resources.string | ForEach-Object {
        $en += $_.name
        if ($_.InnerText -match "(?<!\\)'") { Write-Output "UNESCAPED EN: $($_.name)" }
    }
}
$diff = Compare-Object ($nl | Sort-Object -Unique) ($en | Sort-Object -Unique)
if ($diff) { $diff } else { Write-Output "NL/EN parity OK ($($nl.Count) keys)" }

$allKeys = [System.Collections.Generic.HashSet[string]]::new([string[]]$nl)
$ktRefs = Get-ChildItem "app\src\main\java" -Recurse -Filter "*.kt" |
    Select-String -Pattern "R\.string\.([A-Za-z0-9_]+)" -AllMatches |
    ForEach-Object { $_.Matches } |
    ForEach-Object { $_.Groups[1].Value } |
    Sort-Object -Unique
$missing = $ktRefs | Where-Object { -not $allKeys.Contains($_) }
if ($missing) { "MISSING: $($missing -join ', ')" } else { Write-Output "All $($ktRefs.Count) R.string refs found in XML" }
```

### B. Automated Compiler & R8 Verification (CI)
Every GitHub Actions run executes:
- `./gradlew assembleRelease` (verifies Kotlin compilation, Android resource linking, ProGuard/R8 shrinking, and `isShrinkResources = true`)
- `./gradlew assembleDebug`

### C. On-Device Verification Checklist
After installing the built APK on a test Android phone:
1. **Lock Screen & Boot Behavior:** Locking and waking the phone shows the system lock screen first before unlocking into ClearHome.
2. **Setup Wizard & Permissions:** Verify language selection, GPL-3.0 no-warranty/liability notice, reading size, theme (Warm Light / Dark Mode / High Contrast), swipe direction (Left/Right or Up/Down), and runtime/system permissions.
3. **Home & Hero Card:** Verify Clock, Date, Weather pill, Battery %, Wi-Fi status (especially when disconnected), Notification bell, and full-screen spacing.
4. **Home Customization & Speed Dial:** Test long-pressing a tile → **Move on Home Screen** (tap destination slot + **Done**), tile color changes, Speed Dial contacts, and SOS confirmation dialog before countdown.
5. **Phone & Weather:** Confirm all keypad + Call + `000` buttons remain visible across font sizes; test built-in Weather and external weather app selection (e.g., BOM).
6. **Settings & Updates:** Verify Settings opens unlocked until a custom 4–8 digit PIN is set, Dark Mode toggles cleanly, and manual **Check for updates** checks `PiexlPuck/ClearHome`.

---

## 2. How the APK Is Created

### Option A: Automated Build via GitHub Actions (`.github/workflows/build.yml`)
This is the primary build pipeline (requires no local JDK or Android SDK):
1. Checks out `PiexlPuck/ClearHome` on `ubuntu-latest` with JDK 17 (`temurin`).
2. Reads `VERSION_NAME` directly from `app/build.gradle.kts` (`versionName = "..."`).
3. **Signing configuration:**
   - **If release signing secrets are set** (`SIGNING_KEYSTORE_BASE64`, `SIGNING_KEYSTORE_PASSWORD`, `SIGNING_KEY_ALIAS`, `SIGNING_KEY_PASSWORD`), the workflow decodes the release `.jks` keystore and runs `./gradlew assembleRelease` to produce a release-signed `clearhome-v<VERSION_NAME>.apk`.
   - **If release secrets are not configured (current setup):** It restores (or generates once on cache miss) `~/.android/debug.keystore` under cache key `android-debug-keystore-v2`, runs `./gradlew assembleRelease assembleDebug` to verify R8 release compilation, and packages `app/build/outputs/apk/debug/app-debug.apk` (configured in `app/build.gradle.kts` to sign using `~/.android/debug.keystore` when present so future builds share the exact same certificate for in-place upgrades).
4. Computes `sha256sum clearhome-v<VERSION_NAME>.apk > clearhome-v<VERSION_NAME>.apk.sha256`.

### Option B: Local Build (Optional, if JDK 17 + Android SDK are installed)
From the repository root:
```bash
# Release R8 + Debug APK check
./gradlew assembleRelease assembleDebug
```
Outputs:
- Signed/unsigned Release APK: `app/build/outputs/apk/release/`
- Debug APK: `app/build/outputs/apk/debug/app-debug.apk`

---

## 3. How to Release a New Version to GitHub

1. **Bump the version** consistently before committing:
   - `app/build.gradle.kts`: increment `versionCode` by `1` and set `versionName = "X.Y.Z"`
   - `app/src/main/res/values/strings.xml` and `app/src/main/res/values-en/strings.xml`: update `privacy_version_label` to `X.Y.Z`
   - `README.md`, `README_NL.md`, `PRIVACY.md`: update the `vX.Y.Z` header
2. **Run static XML & `R.string` checks** (Section 1A above).
3. **Commit and push to `main`** on `PiexlPuck/ClearHome`:
   ```bash
   git add -A
   git commit -m "ClearHome vX.Y.Z: summary of changes"
   git push origin main
   ```
4. **Ensure CI runs `.github/workflows/build.yml`:**
   - Pushes to `main` or manual **Actions → Build & Release Android APK → Run workflow (`main`)** build and attach:
     - `clearhome-vX.Y.Z.apk`
     - `clearhome-vX.Y.Z.apk.sha256`
   - Releases are published automatically under tag `vX.Y.Z` at `https://github.com/PiexlPuck/ClearHome/releases/tag/vX.Y.Z` via `softprops/action-gh-release@v2`.
5. **Download & verify locally (recommended):**
   ```powershell
   curl.exe -fsSL -o "app\build\outputs\apk\release\clearhome-vX.Y.Z.apk" "https://github.com/PiexlPuck/ClearHome/releases/download/vX.Y.Z/clearhome-vX.Y.Z.apk"
   curl.exe -fsSL -o "app\build\outputs\apk\release\clearhome-vX.Y.Z.apk.sha256" "https://github.com/PiexlPuck/ClearHome/releases/download/vX.Y.Z/clearhome-vX.Y.Z.apk.sha256"
   (Get-FileHash "app\build\outputs\apk\release\clearhome-vX.Y.Z.apk" -Algorithm SHA256).Hash.ToLower()
   Get-Content "app\build\outputs\apk\release\clearhome-vX.Y.Z.apk.sha256"
   ```
   Confirm the two SHA-256 hashes match exactly before distributing the APK.
