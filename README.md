# GlassWidgets

[![License: Apache 2.0](https://img.shields.io/badge/License-Apache_2.0-CCCCCC.svg?style=flat-square)](LICENSE)
[![Platform](https://img.shields.io/badge/Android-API_26%2B-1A1D22.svg?style=flat-square)](app/build.gradle.kts)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.1.20-1A1D22.svg?style=flat-square)](gradle/libs.versions.toml)

Local-first frosted-glass and monochrome Android widget suite designed to match Samsung One UI `#CCCCCC` folders and custom monochrome icon packs without ads, trackers, or subscription paywalls.

<p align="center">
  <img src="docs/screenshots/widgets-showcase.png" alt="GlassWidgets Showcase" width="48%">
  &nbsp;&nbsp;
  <img src="docs/screenshots/theme-studio.png" alt="GlassWidgets Theme Studio" width="42%">
</p>

## Included Widgets (`v0.1.0`)

| Widget | Size | Capabilities |
| :--- | :--- | :--- |
| **Glass Media Player** | `4×1` | Syncs with YouTube Music and active media sessions via `NotificationListenerService`; optional monochrome album art filter + Prev / Play-Pause / Next controls. |
| **Glass Calendar** | `2×2` | Monochrome month grid (Monday-first) with localized headers and high-contrast today highlight; opens the system calendar on tap. |
| **Glass Screen Time** | `2×1` | Queries today's foreground usage via `UsageStatsManager` and renders a 4-segment monochrome donut chart. |
| **Glass Direct Dial** | `2×1` | Dual frosted contact capsules with custom initials; supports `ACTION_CALL` (when granted) or `ACTION_DIAL` fallback. |
| **Glass Search Bar** | `4×1` | Translucent pill bar with monochrome `G`, voice search trigger, and Google Lens / visual search shortcut. |

## Shared Theme Engine

Every widget draws from a single `ThemeConfig` stored locally in `SharedPreferences`:

- **Base Hex Color** (defaults to `#CCCCCC` to blend seamlessly with translucent One UI folders)
- **Opacity (`0%–45%`)** & **Corner Radius (`8–36 dp`)**
- **Frosted Rim** toggle & **Monochrome Album Art** toggle
- **One-tap Apply to All Widgets** broadcasts `APPWIDGET_UPDATE` across all 5 providers simultaneously

## Architecture

```
com.ihernux.glasswidgets
├── core/         ThemeConfig, ThemeStore, GlassBackgroundRenderer (Canvas 9-free gradient + rim)
├── media/        GlassNotificationListener (MediaSessionManager), MediaStateStore
├── calendar/     CalendarGridBuilder (pure Kotlin, Java Time 6x7 grid)
├── screentime/   ScreenTimeCalculator (UsageEvents foreground aggregator)
├── widget/       5 AppWidgetProviders + WidgetSupport
└── ui/           Jetpack Compose Material 3 Theme Studio
```

## Build & Install

Requires Android SDK (API 36) and JDK 17:

```bash
./gradlew testDebugUnitTest assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Permissions & Privacy

- **Zero network / zero telemetry** in `v0.1.0`.
- `BIND_NOTIFICATION_LISTENER_SERVICE`: used locally on-device solely to read active media metadata and album artwork.
- `PACKAGE_USAGE_STATS`: used locally on-device solely to sum today's screen time and top-4 app shares.
- `CALL_PHONE` *(optional)*: used only if you configure Direct Dial slots and explicitly grant instant calling.

## Roadmap (`v0.2.0`)

- **Dreame Vacuum Cloud Widget**: live battery, cleaned area (`m²`), duration (`min`), Start/Pause, and Return-to-Dock controls powered by the open Tasshack cloud protocol with on-device encrypted credentials.

## License

Licensed under the [Apache License 2.0](LICENSE).
