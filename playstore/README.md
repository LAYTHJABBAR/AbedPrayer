# Play Store release package — الصلاة والقرآن الشيعي

Prepared 2026-12-09. Start with **GUIDE-AR.md** (step-by-step, Arabic).

| Item | File |
|---|---|
| Store upload (AAB, v1.3 / versionCode 4, targetSdk 36) | `AbedPrayer-release.aab` |
| Release-signed APK for own testing | `AbedPrayer-release.apk` |
| Release keystore + password | `release.keystore`, `KEYSTORE-KEEP-SAFE.txt` (chmod 600 — back up, never share/commit) |
| Rebuild release | `./build-release.sh` |
| Store icon / feature graphic / adaptive icon | `assets/` |
| Listing texts AR+EN, store settings, screenshot guide | `listing/` |
| Privacy policy (HTML+TXT), Console questionnaire answers | `compliance/` |

Still needed from Layth: Play Console account ($25 + ID), public privacy
policy URL (GitHub Pages suggested), contact email, 4–6 real screenshots
from his phone, 12 closed-test testers for 14 days.
