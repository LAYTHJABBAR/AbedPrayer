# الصلاة والقرآن الشيعي (Abed Prayer)

Free, ad-free, fully offline Android app for Layth: Ja'fari (Shia) prayer
times, Qibla compass, customizable adhan alerts, and a Uthmani-script Quran
reader with bookmark. Pure Java, framework APIs only, no dependencies, no
tracking, **no INTERNET permission at all**.

Package `com.layth.abedprayer`, versionCode 4 / versionName 1.3,
minSdk 26, targetSdk 36. RTL Arabic UI, dark theme.

## Install
Copy `AbedPrayer.apk` to the phone, tap it, allow "Install unknown apps" for
the app you opened it from, then Install. On first launch allow
**notifications**. For the adhan to fire exactly on time also allow
**exact alarms** (button appears on the home screen if not granted) and, if
alerts seem late, exempt the app from battery optimization.

## Prayer times (Ja'fari, on-device)
Standard PrayTimes astronomical algorithm with Institute of Geophysics,
University of Tehran parameters: Fajr 17.7°, Maghrib 4.5°, Isha 14°,
Asr shadow factor 1, Dhuhr at solar noon, Ja'fari midnight (midpoint
Maghrib→Fajr) and sunset shown as extra info. High-latitude angle-based
adjustment included (needed in Calgary summers when the sun never reaches
17.7° below the horizon). Location: GPS/network if permitted, built-in city
list (Calgary default, Baghdad, Najaf, Karbala, Mashhad, Qom, Tehran,
Mecca, Medina, Toronto, London), or manual lat/lon. Hijri date via the
framework ICU `IslamicCalendar`.

Accuracy check (development, 2026-12-09, Calgary 51.0447,-114.0719,
America/Edmonton) vs Aladhan API method 7 (Tehran): **exact match to the
minute** — Fajr 07:28, Sunrise 09:28, Dhuhr 13:29, Asr 15:13, Sunset 17:30,
Maghrib 17:58, Isha 19:05. (Aladhan's "Midnight" 01:29 is the standard
sunset→sunrise midpoint; this app shows the Ja'fari Maghrib→Fajr midpoint,
00:43.) Qibla bearing from Calgary ≈ 25.0°.

## Qibla compass
Great-circle bearing to the Kaaba (21.4225, 39.8262). Rotating dial using
the rotation-vector sensor (accelerometer+magnetometer fallback), Kaaba
marker, live heading + "turn left/right" guidance, green + vibration when
aligned within 3°, figure-8 calibration hint. No-sensor devices get the
static bearing.

## Adhan alerts (customizable)
- Master toggle + per-prayer toggles (Sunrise off by default), optional
  pre-alert 0/5/10 minutes before.
- Exact alarms (`SCHEDULE_EXACT_ALARM`, user-granted via Settings; inexact
  fallback until granted), re-armed daily, after each alert, and on boot.
- At prayer time a foreground service (mediaPlayback) plays the alert fully
  with screen off; notification has a Stop (إيقاف) button.
- **Default sound:** bundled Arabic voice announcements in `assets/`
  (`adhan_fajr.mp3`, `adhan_sunrise.mp3`, `adhan_dhuhr.mp3`, `adhan_asr.mp3`,
  `adhan_maghrib.mp3`, `adhan_isha.mp3`) — «حان الآن وقت أذان المغرب» with
  the prayer name substituted, spoken twice. Works on any phone, no Arabic
  TTS voice needed. (v1.0 used device TTS; v1.1 bundled these recordings.
  No full adhan recording is bundled.)
- **Custom sound:** pick any audio file from device storage
  (`ACTION_OPEN_DOCUMENT`, persisted URI permission) — one file for all
  prayers, plus optional per-prayer overrides, clear buttons, and a
  preview button in Settings.

## Quran reader
- Full text in Uthmani script, bundled offline in
  `assets/quran_uthmani.txt` (1.37 MB). Source: AlQuran Cloud API edition
  `quran-uthmani` (Tanzil Uthmani text), fetched at build time and verified:
  **114 surahs, 6236 ayahs**. Attribution: Tanzil Project / AlQuran Cloud.
- Font: **Amiri Quran** (`assets/AmiriQuran.ttf`, 137 KB), SIL Open Font
  License 1.1 (The Amiri Quran Project Authors, via Google Fonts).
- Surah list with Arabic names, ayah counts, Meccan/Medinan; search by
  Arabic/English name or number. Ayah-by-ayah reading with ﴿١﴾ markers,
  adjustable font size, dark theme.
- Last-read position (surah + ayah) saved automatically while scrolling;
  "متابعة القراءة" (continue reading) on home and Quran screens resumes
  there; manual bookmark button in the reader.
- Full-text search is not included in v1 (surah search only).

## Permissions
Location (prayer/Qibla for your position; optional — cities/manual work
without it), POST_NOTIFICATIONS (adhan alerts), SCHEDULE_EXACT_ALARM
(on-time adhan), RECEIVE_BOOT_COMPLETED (re-arm after restart),
FOREGROUND_SERVICE + MEDIA_PLAYBACK (play full adhan), VIBRATE (Qibla
alignment), WAKE_LOCK. No INTERNET permission: everything is offline.

## Rebuild
`./build.sh` — manual aapt2 → javac → d8 → zipalign → apksigner using the
toolchain in `~/workspace/android-build/`. Signed with the debug keystore in
this folder (separate from Abed Scores); keep it for updates.

## Known limitations
- Not runtime-tested on a device/emulator (none available in the build
  environment); correctness rests on the verified calculation above, clean
  compile/dex/sign, and badging. First install is the real test — check the
  preview button in adhan settings and one prayer alert.
- Default announcement uses the bundled voice recordings, so it works
  even without an Arabic TTS voice on the phone.
- Some OEM battery savers can delay background alerts; exempt the app from
  battery optimization if needed. If Android blocks the foreground service
  start, a high-priority notification is posted as fallback.
- Compass accuracy depends on the phone's magnetometer and nearby metal.
