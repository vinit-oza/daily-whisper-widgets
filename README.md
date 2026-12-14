# Echo (daily-whisper-widgets)

A calm, private quotes and reminders app for Android. Everything runs on your phone: no account, no tracking.

## What it does
- **Quote widgets** for the home screen: choose topic, font, size, bold/italic, alignment and background. Changes show right away. Open any quote and tap **Show in widget** to put that exact quote on it. A reminders widget shows what's next, with streaks and a check button.
- **Library** of 61 English motivation quotes, plus your own. Search, favourites, share as text or image.
- **AI tab** (optional): pick a topic or type what you want and get only that kind of quote. Answer "Save this quote? Yes / No"; saved ones go to **My AI library**, each with Show in widget. Echo can add a few new quotes each day while AI is on.
- **Reminders** with three styles: **Full alarm**, **Pop-up (not an alarm)** that shows "It's time: <title>" once, and **Gentle notification**. Repeat rules, snooze, skip, done and streaks.
- **Lock screen** (off by default): quote wallpaper and a quiet quote notification.
- **Backup** export/import as JSON.

## Build
Needs JDK 17+ and the Android SDK (compileSdk 37.2).
```
python3 tools/build_db.py          # builds app/src/main/assets/databases/library.db
./gradlew :app:assembleRelease     # debug-signed, installable APK
./gradlew :app:testDebugUnitTest
```
Package `com.echo.app`, minSdk 26. Quotes live in `tools/content/*.txt`; rerun `build_db.py` after editing.
The Gradle wrapper, the Noto Sans Devanagari font (SIL OFL) and the prebuilt `library.db` are included.

## Your own OpenRouter key (for AI)
1. Create a free account at openrouter.ai and make an API key.
2. In Echo, paste it on first launch or in **Settings > AI > Save key**. It's stored encrypted on the phone (Android Keystore) and never leaves it except in requests to OpenRouter.
3. Default model is `meta/muse-ember-1.1:free`; change it under Settings > AI > Change model. Free models may need allowing in your OpenRouter privacy settings.

No key is in this repository.

## Permissions
Notifications, exact alarms ("Alarms & reminders"), full-screen notifications (pop-up and alarm over the lock screen), internet (AI only), set wallpaper (optional lock-screen quote).

## Status
Built without an emulator, so not every screen has been tried on a device. Screenshots are not included.

MIT licensed. See LICENSE.
