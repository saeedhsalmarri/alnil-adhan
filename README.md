# Al-Nil Adhan (`com.alnil.adhan`)

A complete, offline-first native Android Adhan application built with **Kotlin**, **Jetpack Compose**, and **Material 3**.

## Key Features

- **12-Language Global Localization & RTL/LTR Support**:
  - Full translations in **English** (`values`), **Arabic 🇦🇪** (`values-ar`, RTL), **French** (`values-fr`), **Spanish** (`values-es`), **German** (`values-de`), **Turkish** (`values-tr`), **Indonesian** (`values-in`), **Malay** (`values-ms`), **Urdu** (`values-ur`, RTL), **Persian** (`values-fa`, RTL), **Russian** (`values-ru`), and **Bengali** (`values-bn`).
  - Automatic first-launch device-language detection (falls back cleanly to English if unsupported) plus a native **Language Selector** bottom sheet in Settings powered by `AppCompatDelegate.setApplicationLocales()` / Android 13+ `LocaleManager` and `generateLocaleConfig = true` (`resources.properties`).
  - Localized background notifications: `PrayerAlarmReceiver`, `AdhanPlaybackService`, and `AdhanNotificationHelper` wrap context with `LocaleContextHelper` so notification titles, bodies, channels, and the **"Stop Adhan"** action button match the active app language.
- **Mobile-First 4-Tab Phone UI**:
  - Edge-to-edge layout with `WindowInsets.safeDrawing` and adaptive status/navigation bar contrast.
  - **Prayers**: Hero card with next prayer, tabular LTR `HH:MM:SS` countdown, Hijri & Gregorian dates, location switcher, and compact scrollable daily timetable.
  - **Qibla**: Smooth sensor-driven compass (`TYPE_ROTATION_VECTOR` + Accelerometer/Magnetometer fallback, `GeomagneticField` true-north correction), visual + haptic alignment feedback, distance to Makkah, and calibration tips.
  - **Audio**: Bundled Alafasy standard & Fajr recordings (`res/raw/adhan_afasy.mp3` & `res/raw/adhan_fajr_afasy.mp3`), custom MP3 import into offline storage, Alarm vs Media volume channel toggle, and a prominent **"Test Adhan (10s)"** button.
  - **Settings**: 12-language selector sheet, GPS + offline city picker (defaulting to **Sharjah, UAE**), UAE/Dubai + Umm al-Qura + Muslim World League calculation methods, `-10..+10` minute per-prayer offsets, Light/Dark/System theme toggle, and Permissions / **Samsung One UI Unrestricted** battery shortcuts.
- **Exact Background Scheduling (No WorkManager)**:
  - Uses `AlarmManager.setExactAndAllowWhileIdle()` via `PrayerAlarmScheduler`, `PrayerAlarmReceiver`, and `BootReceiver`, launching `AdhanPlaybackService` (`foregroundServiceType="mediaPlayback"`) with a `PARTIAL_WAKE_LOCK`.
- **Offline Persistence**:
  - Stores all settings, offsets, custom MP3 paths, language/theme preferences, and cached coordinates in **Jetpack DataStore**.

## Building & Testing

```bash
./gradlew testDebugUnitTest assembleDebug
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.
