# BCR GUI X (Native Kotlin • Material 3 Expressive)

Ultra-fast native Android companion app for [BCR (Basic Call Recorder)](https://github.com/chenxiaolong/BCR) and other Android call recorders, rewritten from scratch in **Kotlin + Jetpack Compose + Material 3 Expressive**.

Forked from [nicorac/bcr-gui](https://github.com/nicorac/bcr-gui) — completely eliminating Ionic/Angular/Capacitor WebView overhead for instant startup, 120Hz scrolling, and native Android 16 Material 3 Expressive UI.

## Highlights

- **100% Native Kotlin & Jetpack Compose** — zero WebView, zero JS bridge, instant cold start.
- **Material 3 Expressive (`material3 1.5.0`)**:
  - `MaterialExpressiveTheme` with spring physics (`MotionScheme.expressive()`)
  - Dynamic Color (Material You) + Light / Dark / System + Pure Black AMOLED mode
  - Segmented grouped cards (`24dp` outer / `6dp` inner corners) grouped by date
  - Interactive **`LinearWavyProgressIndicator`** seekbar that waves during playback
  - Morphing circle ↔ squircle Play/Pause controls & multi-select floating toolbar
- **Fast SAF & Metadata Engine**:
  - Direct `DocumentsContract` cursor queries + parallel BCR `.json` metadata parsing
  - Compatible with existing `.bcr-gui-database.json` files (schema v2)
  - Supports BCR v1.49+ JSON metadata and filename regex fallback with 7 built-in recorder presets (BCR, ColorOS, GrapheneOS, Huawei, LineageOS, ShizuCallRecorder, True Phone) + custom pattern editor with live preview
- **Native Media3 ExoPlayer**:
  - Supports OGG/Opus, M4A, FLAC, WAV, AMR (with constant-bitrate seeking), MP3
  - Proximity sensor automatic earpiece routing + manual speaker/earpiece toggle
  - Variable playback speed (`0.75×`, `1×`, `1.25×`, `1.5×`, `2×`) and configurable seek step
  - Background `MediaSessionService` with media notification and `com.chiller3.bcr.provider` `ACTION_VIEW` intent support
- **Contacts & Management**:
  - Instant search, direction filters (All / Incoming / Outgoing / Conference), sorting (date & duration)
  - Multi-select batch share & delete
  - E.164 contact lookup, caller rename (single or all recordings for a number), create/edit Android contact
  - Settings JSON export & import

## Build

```bash
./gradlew assembleDebug
./gradlew assembleRelease
./gradlew testDebugUnitTest
```

## License

GNU General Public License v3.0 — see [LICENSE](LICENSE).
