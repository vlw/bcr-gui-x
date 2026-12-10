<div align="center">

<p>
  <a href="README.ru.md"><img src="https://img.shields.io/badge/%D0%A7%D0%98%D0%A2%D0%90%D0%A2%D0%AC_%D0%9D%D0%90_%D0%A0%D0%A3%D0%A1%D0%A1%D0%9A%D0%9E%D0%9C-1E9E49?style=for-the-badge&logo=googletranslate&logoColor=white" alt="Читать на русском" /></a>
  <a href="https://4pda.to/forum/index.php?showtopic=1131339"><img src="https://img.shields.io/badge/4PDA-Forum%20Thread-0072BC?style=for-the-badge" alt="4PDA Forum Thread" /></a>
</p>

<img src="docs/icon.avif" alt="BCR GUI X icon" width="112" />

# BCR GUI X

**Ultra-fast 100% native Kotlin & Material 3 Expressive companion app for [BCR (Basic Call Recorder)](https://github.com/chenxiaolong/BCR) and Android call recorders.**

<!-- Tech & Platform Badges -->
<p>
  <a href="https://kotlinlang.org/"><img src="https://img.shields.io/badge/Kotlin-2.2.10-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin 2.2.10" /></a>
  <a href="https://developer.android.com/compose"><img src="https://img.shields.io/badge/Jetpack%20Compose-2026.12-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" /></a>
  <a href="https://m3.material.io/"><img src="https://img.shields.io/badge/Material%203-Expressive-1E9E49?style=for-the-badge&logo=materialdesign&logoColor=white" alt="Material 3 Expressive" /></a>
  <a href="https://developer.android.com/media/media3"><img src="https://img.shields.io/badge/Media3-ExoPlayer%201.11-FF6F00?style=for-the-badge&logo=android&logoColor=white" alt="Media3 ExoPlayer" /></a>
  <img src="https://img.shields.io/badge/Android-10%2B%20(API%2029%E2%80%9337)-3DDC84?style=for-the-badge&logo=android&logoColor=111111" alt="Android 10+" />
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-GPL--3.0-1B6D3D?style=for-the-badge&logo=gnu&logoColor=white" alt="GPL-3.0 License" /></a>
</p>

<!-- Live GitHub Counters -->
<p>
  <a href="https://github.com/vlw/bcr-gui-x/releases/latest"><img src="https://img.shields.io/github/v/release/vlw/bcr-gui-x?style=flat-square&logo=github&color=1E9E49&labelColor=171D18&label=Release" alt="Latest Release" /></a>
  <a href="https://github.com/vlw/bcr-gui-x/releases"><img src="https://img.shields.io/github/downloads/vlw/bcr-gui-x/total?style=flat-square&color=34C759&labelColor=171D18&label=Downloads" alt="Total Downloads" /></a>
  <a href="https://github.com/vlw/bcr-gui-x/actions/workflows/release.yml"><img src="https://img.shields.io/github/actions/workflow/status/vlw/bcr-gui-x/release.yml?style=flat-square&logo=githubactions&logoColor=white&label=Release%20CI&labelColor=171D18" alt="Release Workflow" /></a>
  <a href="https://github.com/vlw/bcr-gui-x/stargazers"><img src="https://img.shields.io/github/stars/vlw/bcr-gui-x?style=flat-square&logo=github&color=1E9E49&labelColor=171D18" alt="GitHub Stars" /></a>
  <a href="https://github.com/vlw/bcr-gui-x/network/members"><img src="https://img.shields.io/github/forks/vlw/bcr-gui-x?style=flat-square&logo=git&color=2B638B&labelColor=171D18" alt="GitHub Forks" /></a>
  <a href="https://github.com/vlw/bcr-gui-x/issues"><img src="https://img.shields.io/github/issues/vlw/bcr-gui-x?style=flat-square&color=EA4335&labelColor=171D18" alt="Open Issues" /></a>
  <a href="https://github.com/vlw/bcr-gui-x/commits/dev"><img src="https://img.shields.io/github/last-commit/vlw/bcr-gui-x/dev?style=flat-square&color=4E6353&labelColor=171D18" alt="Last Commit" /></a>
  <img src="https://img.shields.io/github/repo-size/vlw/bcr-gui-x?style=flat-square&color=1B6D3D&labelColor=171D18" alt="Repo Size" />
</p>

<p>
  <a href="https://github.com/vlw/bcr-gui-x/releases/latest">Download APK</a> •
  <a href="#screenshots">Screenshots</a> •
  <a href="#highlights">Highlights</a> •
  <a href="#supported-recorders">Supported Recorders</a> •
  <a href="#verification">Verification</a> •
  <a href="#build">Build</a>
</p>

</div>

---

> Rewritten from scratch in **100% native Kotlin + Jetpack Compose**, forked from [nicorac/bcr-gui](https://github.com/nicorac/bcr-gui).
> Completely eliminates Ionic / Angular / Capacitor WebView overhead for instant cold start, 120Hz scrolling, native Android Predictive Back, and full `.bcr-gui-database.json` compatibility.

---

## Screenshots

<div align="center">
<table>
  <tr>
    <td align="center" width="25%">
      <img src="docs/screenshots/01-recordings-light.avif" alt="Recordings list and wavy player in Light theme" width="210" /><br />
      <sub><b>Light Theme</b><br />Grouped cards & wavy player</sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/screenshots/02-player-speed-dark.avif" alt="Custom playback speed ruler in Dark theme" width="210" /><br />
      <sub><b>Dark Theme</b><br />Tactile 0.5×–2.5× speed ruler</sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/screenshots/03-output-amoled.avif" alt="3-way audio output selector in Pure Black AMOLED theme" width="210" /><br />
      <sub><b>AMOLED Pure Black</b><br />Auto / Speaker / Earpiece</sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/screenshots/04-settings-dark.avif" alt="Expressive Settings screen in Dark theme" width="210" /><br />
      <sub><b>Settings</b><br />Expressive segmented cards</sub>
    </td>
  </tr>
</table>
</div>

---

## Highlights

### 🎨 Material 3 Expressive UI
- **`MaterialExpressiveTheme` & Spring Physics** — built on `material3 1.5.0` with `MotionScheme.expressive()` and smooth 120Hz animations.
- **Theming** — Dynamic Color (Material You), Light / Dark / System modes, and true **Pure Black AMOLED** mode.
- **Segmented Grouped Cards** — date-grouped recording lists (`24dp` outer / `6dp` inner corners) with expandable detail drawers.
- **Native System Navigation** — real multi-Activity architecture (`MainActivity`, `SettingsActivity`, `AboutActivity`) with authentic OEM transitions and native Android Predictive Back gestures.
- **Modern Adaptive & Monochrome Icon** — Material 3 Expressive vector icon with full themed/monochrome launcher support.

### 🎧 Expressive Audio Player
- **Zero-Lag 120Hz Wavy Seekbar** — custom `ExpressiveWavySeekBar` that waves during playback, smoothly flattens on pause or scrub, and uses optimistic seek targeting with zero snap-back flicker.
- **Tactile Speed Ruler (`0.5×–2.5×`)** — draggable precision ruler with `0.1×` steps, `0.25×` intermediate stops (`0.75×`, `1.25×`, `1.75×`, `2.25×`), haptic ticks, `−` / `+` buttons, quick presets, and instant `1×` reset.
- **3-Way Persistent Audio Output** — switch between **Auto** (proximity sensor automatic earpiece routing), **Speaker** (proximity sensor fully disabled), and **Earpiece**.
- **Native Media3 ExoPlayer** — plays **OPUS/OGG, M4A, FLAC, WAV, AMR** (with constant-bitrate seeking), and **MP3** via background `MediaSessionService` with media notification controls and `com.chiller3.bcr.provider` `ACTION_VIEW` support.

### ⚡ Fast SAF & Rich Metadata Engine
- **Single-Cursor SAF Scanner** — direct `DocumentsContract` queries + parallel BCR v1.49+ `.json` metadata parsing.
- **Full Technical Audio Details** — displays format, channels (`Mono` / `Stereo`), bitrate (`kbps`), and sample rate (`kHz`) from BCR metadata or on-demand `MediaExtractor` probing.
- **Real SIM Carrier Names** — resolves human-readable SIM labels (e.g. `T-Mobile`, `Vodafone`) via `SubscriptionManager`.
- **Database Compatible** — reads and writes `.bcr-gui-database.json` (schema v2) seamlessly alongside the original BCR-GUI.

### 👤 Contacts & Management
- **Rich Contact Badges** — circular contact thumbnails (LRU-cached), deterministic Material 3 tonal initials for named contacts, and a clean person glyph for unsigned numbers, with inline colored call direction arrows.
- **Instant Filtering & Search** — zero-lag `TextFieldState` search bar, direction filter chips (`All`, `Incoming`, `Outgoing`, `Conference`), and sorting by date or duration.
- **Batch & Contact Actions** — multi-select floating toolbar for batch share/delete, E.164 contact lookup, caller rename (single or all recordings for a number), create/edit Android contact, and JSON settings export/import.
- **Built-in Verified Auto-Updater** — checks GitHub Releases automatically, downloads updates in background with SHA-256 verification against `SHA256SUMS.txt`, previews release notes, and links directly to the GitHub changelog.
- **Localized** — English and Russian (`en` / `ru`).

---

## Supported Recorders

BCR GUI X parses BCR `.json` sidecar metadata automatically and ships with **7 built-in filename regex presets** plus a live-preview custom pattern editor:

| Recorder | Metadata Source | Built-in Preset |
| :--- | :--- | :---: |
| **BCR (Basic Call Recorder)** | JSON metadata + filename fallback | ✅ |
| **ColorOS / OxygenOS / Realme UI** | Filename regex | ✅ |
| **GrapheneOS** | Filename regex | ✅ |
| **Huawei / EMUI** | Filename regex | ✅ |
| **LineageOS** | Filename regex | ✅ |
| **ShizuCallRecorder** | Filename regex | ✅ |
| **True Phone** | Filename regex | ✅ |
| **Custom Recorder** | User-defined named-group regex + live preview | ✅ |

---

## Tech Stack

| Layer | Technology |
| :--- | :--- |
| **Language** | Kotlin `2.2.10` + Coroutines `1.10.2` + Kotlinx Serialization `1.9.0` |
| **UI** | Jetpack Compose (`compose-bom 2026.12.00`) + Material 3 Expressive (`1.5.0`) |
| **Media** | AndroidX Media3 ExoPlayer & MediaSession `1.11.1` |
| **Storage & Prefs** | Android Storage Access Framework (SAF) + DataStore Preferences `1.3.0` |
| **Build System** | AGP `9.5.3` • Gradle `9.8.2` • Compile SDK `37.2` • Target SDK `37` • Min SDK `29` |
| **Package ID** | `com.github.vlw.bcrgui` *(installs side-by-side with `com.github.nicorac.bcrgui`)* |

---

## Verification

Every official release on [GitHub Releases](https://github.com/vlw/bcr-gui-x/releases) is built cleanly in GitHub Actions, signed with the dedicated **ECDSA P-384 (`secp384r1` / `SHA384withECDSA`)** release certificate (APK Signature Scheme v2 & v3, `dependenciesInfo` stripped), verified with `apksigner`, and cryptographically attested with **GitHub Artifact Attestations (SLSA Build Provenance)**:

- **Signing Certificate SHA-256 Fingerprint:**
  ```text
  81:F5:C8:1B:44:3B:57:38:1A:E5:F3:CE:2A:EB:46:76:B6:8B:67:C4:C6:69:5A:6A:57:F6:24:61:F7:87:E8:90
  ```
- **Verify SLSA Build Provenance:**
  ```bash
  gh attestation verify BCR-GUI-X-v2.0.1-release.apk --repo vlw/bcr-gui-x
  ```
- **Verify APK Signature & Checksum:**
  ```bash
  sha256sum -c SHA256SUMS.txt
  apksigner verify --verbose --print-certs BCR-GUI-X-v2.0.1-release.apk
  ```

---

## Build

Requires **JDK 21** and the Android SDK (`compileSdk 37.2`).

```bash
# Clone the repository
git clone https://github.com/vlw/bcr-gui-x.git
cd bcr-gui-x

# Run unit tests
./gradlew testDebugUnitTest

# Build debug or release APK
./gradlew assembleDebug
./gradlew assembleRelease
```

---

## Credits & License

- Original project & `.bcr-gui-database.json` format by [nicorac/bcr-gui](https://github.com/nicorac/bcr-gui).
- Built as a companion for [chenxiaolong/BCR (Basic Call Recorder)](https://github.com/chenxiaolong/BCR).
- Licensed under the **GNU General Public License v3.0** — see [LICENSE](LICENSE) for details.
