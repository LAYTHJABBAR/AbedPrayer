# Play Console questionnaire answers — الصلاة والقرآن الشيعي

Copy these answers into Play Console exactly. They are truthful for this
build: no INTERNET permission, no SDKs, no accounts, no ads.

## 1. Data safety form
- **Does your app collect or share any of the required user data types?**
  → **No.**
  (Play defines "collect" as transmitting data off the device. This app
  has no internet permission and transmits nothing. Location is accessed
  on-device only to compute prayer times/Qibla and is never transmitted,
  so it is not "collected" under Play's definition.)
- If Console still asks follow-ups after "No", they should not appear.
- **Data encrypted in transit:** not applicable (no data leaves the device).
- **Data deletion:** not applicable (no data collected; local settings are
  removed on uninstall).

## 2. Content rating questionnaire (IARC)
Category: **Reference / Books** (or "Utility" if offered).
- Violence (realistic/cartoon/fantasy): **No**
- Sexual content / nudity: **No**
- Profanity / crude humour: **No**
- Alcohol, tobacco, drugs: **No**
- Gambling (real or simulated): **No**
- Horror / scary content: **No**
- User-generated content / users can communicate or share: **No**
- Shares user location with others: **No**
- Digital purchases: **No**
- Expected rating: **Everyone** (ESRB) / PEGI 3 / USK 0.

## 3. Ads declaration
- **Does your app contain ads?** → **No.**

## 4. App access
- **All functionality is available without special access** (no login,
  no credentials, no region lock). Nothing to give reviewers.

## 5. Target audience and content
- Target age groups: **13 and over** (do not tick under-13 groups;
  the app is not designed for children).
- **Appeals to children?** No.
- News / government / financial / health declarations: **No** to all.

## 6. Permission declarations (App content → Sensitive permissions)

### Exact alarms — SCHEDULE_EXACT_ALARM
The app deliberately uses SCHEDULE_EXACT_ALARM (user-granted in system
Settings) rather than the restricted USE_EXACT_ALARM, so no policy
exception is needed. If Console asks for a justification, use:

> This is a prayer-times app. Its core function is to alert the user at
> the exact minute of each of the five daily prayers (adhan), including
> when the app is closed. Inexact alarms can be delayed by many minutes,
> which would make the alert useless. The permission is requested only
> so the user can grant it in system Settings; without it the app falls
> back to inexact alarms.

### Foreground service — mediaPlayback (FOREGROUND_SERVICE_MEDIA_PLAYBACK)
Console requires a declaration (and may ask for a demo video). Use:

> The foreground service plays the adhan (call to prayer) audio alert at
> prayer time, including when the screen is off, and stops when playback
> finishes or the user taps Stop in the notification. Playback is
> user-configured (built-in announcement or an audio file the user
> picks), starts only at scheduled prayer times the user enabled, and
> shows a visible notification with a stop action while running.
> No other background work is performed.

Demo video tip if asked: screen-record enabling a prayer alert a minute
ahead, lock the phone, show the adhan playing with its notification and
Stop button.

### Location (ACCESS_FINE_LOCATION / ACCESS_COARSE_LOCATION)
Not a restricted permission requiring a declaration form, but if asked:

> Location is used only on the device to calculate prayer times and
> Qibla direction for the user's position. It is optional (city list and
> manual coordinates work without it), never transmitted, never stored
> off-device. The app has no internet permission.

## 7. Other declarations
- **16 KB page size:** app contains no native (.so) libraries — nothing
  to align; compliant by construction.
- **Photo/video permissions:** none requested (adhan file is picked via
  the system document picker, no storage permission).
- **Background location:** not requested.
- **Accessibility service / device admin / VPN / SMS / call log:** none.
