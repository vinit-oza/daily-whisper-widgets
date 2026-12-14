# Echo: Plan (Phase 0, answers folded in)

## Decisions (these override anything below)

1. App name **Echo**, package `com.echo.app`.
2. Daily quote 7:00 AM, default snooze 10 min. Quote time, snooze and content mix are all editable in Settings.
3. Priority categories: motivation and shayari.
4. Lock screen wallpaper and quote notification are **off by default**, offered on first launch.
5. **No Urdu script anywhere.** Content is English, Hindi (Devanagari) and Hinglish only, shayari included. No Noto Nastaliq, no Urdu bitmap-text widget option. Urdu-origin poets (Ghalib, Mir, Iqbal) are used only through Hindi (Devanagari) and Roman renderings plus English meanings.
6. Each reminder chooses full alarm or gentle notification; **full alarm is the default**.
7. Every-N-hours streaks: a day counts only if all that day's occurrences are Done.
8. A `BestStreak` table keeps best streaks beyond the 90-day log pruning.
9. Debug-signed installable APK (no release keystore). Code goes to GitHub later, but I ask before creating or pushing any repo.
10. About 300 items from my own knowledge with a `confidence` column, for you to spot-check.

Nothing below changes these. Where older text mentions Urdu, Still, or a release keystore, ignore it.


## 1. Where I can and cannot build

| Item | Status in this session |
|---|---|
| JDK + Gradle | Present (Gradle at /opt/gradle) |
| Android SDK, emulators, adb | **Not installed**. dl.google.com and maven.google.com are reachable, so I can try installing SDK command-line tools and build APKs here. |
| Emulators / real phone | **Cannot run here** (no device, likely no KVM). All "test on Android 8 / 12 / 14 / newest" steps are done by you on your phone or in your Android Studio. I can run JVM unit tests and Gradle builds here. |
| openrouter.ai | **Blocked by this session's network**, so I could not re-check the free model names. Phase 6 needs that host allowed, or you confirm the names. |
| Newest stable SDK | I will read it from the official docs/Google Maven when Phase 1 starts and tell you the exact number. I will not guess it now. |

## 2. Architecture

Single module `app`, single activity, Compose Navigation, manual DI via one `AppContainer`. No background service. Everything user-visible while the app is closed is driven by AlarmManager (reminders) and one chained WorkManager job (quote refresh).

```
com.echo.app
  App.kt, MainActivity.kt, AppContainer.kt
  data/
    db/        Room: AppDatabase, DAOs, entities (library prepopulated via createFromAsset)
    settings/  DataStore (Preferences) + SecretStore (Keystore AES-GCM)
    repo/      QuoteRepository, ReminderRepository, MoodRepository, ConfigRepository
  domain/
    streak/    StreakCalculator (pure Kotlin, unit tested)
    repeat/    RepeatRule, NextTriggerCalculator (pure Kotlin, unit tested)
    mood/      MoodTagMatcher (keyword rules)
    daily/     DailyPicker (deterministic item for a given date, shared by every surface)
  ui/
    theme/     Colors, Type, Glass tokens
    components/ GlassCard, GlassSheet, GlassBottomBar, GlassButton, GlassToggle, GlassTextField, GlassChip
    today/ library/ reminders/ settings/ alarm/ onboarding/
  widget/      QuoteWidget (Glance), RemindersWidget (Glance), config activities, receivers
  lockscreen/  WallpaperRenderer, WallpaperApplier, LockNotification
  alarm/       AlarmScheduler, AlarmReceiver, BootReceiver, ReminderNotifier, AlarmActivity
  work/        RefreshWorker (widgets + wallpaper + notifications together, then reschedules itself)
  ai/          OpenRouterClient, AiRepository (Phase 6 only)
tools/
  content/quotes.json   editable source of truth
  build_db.py           builds assets/databases/library.db from the JSON
```

Key rule: one `DailyPicker(date, seed, filters)` function chooses "today's item". Widgets, wallpaper, lock notification and quote-of-the-day all call it, so they always show the same item. "Next" bumps a stored offset.

Dependencies (each justified when added): Compose BOM, Material 3, Navigation Compose, Glance (appwidget + material3), Room (+ KSP), DataStore, WorkManager, kotlinx.serialization, OkHttp (Phase 6 only), LeakCanary (debug only), baseline profile + Macrobenchmark (test only). Paging: Room's `PagingSource` via `androidx.paging` (needed so lists never load the whole library). Nothing else.

## 3. Data models

| Model | Fields (main ones) |
|---|---|
| **Quote** | id, text, transliteration?, meaning, meaningHi?, author, language (en/hi/ur/hinglish), kind (quote/shayari/poem/couplet), source, licenseNote, isUserAdded, createdAt |
| **Category** | id, name (many-to-many with Quote via QuoteCategory); mood tags in QuoteTag(quoteId, tag) |
| **Favourite** | quoteId (PK), savedAt |
| **MoodEntry** | id, dateEpochDay, mood, note?, createdAt (local only) |
| **Reminder** | id, title, note, hour, minute, startDate, repeatType (ONCE/DAILY/WEEKDAYS/DAYS/EVERY_N_HOURS/MONTHLY), daysMask, intervalHours, windowStart, windowEnd, dayOfMonth, mode (ALARM/GENTLE), soundUri?, vibrate, snoozeOverride?, enabled, createdAt, zoneIdAtCreation |
| **ReminderLog** | id, reminderId, scheduledAtLocal (date+time), outcome (DONE/SKIPPED/MISSED/SNOOZED), actedAt; pruned after 90 days |
| **WidgetConfig** | appWidgetId (PK), sources, languages, showPoet, showMeaning, fontFamily, sizeStep, bold, italic, align, bgOpacity, intervalMode, changeTime, currentQuoteId, offset |
| **LockScreenConfig** (DataStore) | wallpaperOn, wallpaperPosition, wallpaperFontSize, originalWallpaperSaved, notificationOn, quoteTime, interval |

Room schema is exported and versioned from day one so user data (own quotes, favourites, reminders, history) survives upgrades; the shipped library is merged by id and never overwrites `isUserAdded` rows.

## 4. How streaks work

Computed from `ReminderLog` plus the reminder's repeat rule, never a stored counter.

1. Generate the reminder's *scheduled occurrences* going backwards from today (by date, in the reminder's rule), skipping days it was not scheduled.
2. Look up the outcome for each occurrence. `DONE` extends the streak. `SKIPPED` and `MISSED` break it. `SNOOZED` is not final: it resolves to whichever final outcome follows.
3. Current streak = consecutive DONE from the most recent finished occurrence backwards. Today's still-pending occurrence neither extends nor breaks it.
4. Best streak = longest DONE run, using a single SQL query over a small window for the current value and a bounded scan of at most 90 days of logs for best.
5. Dates are local dates (not instants), so time zone and DST changes cannot split or merge a day. Edits to the schedule apply to future occurrences only; past ones are judged by the rule that was active, stored on the log row.
6. Every-N-hours reminders count a day as DONE when all occurrences that day are DONE (to confirm in Q7).

**Note:** logs are pruned at 90 days, so "best streak" is the best within the last 90 days unless you want a small `BestStreak` table that survives pruning. I recommend adding it (Q8).

## 5. Permissions and lock screen by Android version

| Need | Android 8-11 | Android 12-13 | Android 14 | Newest (15+/16) | How handled |
|---|---|---|---|---|---|
| Notifications | Channels only | 13: `POST_NOTIFICATIONS` runtime | same | same | Ask just-in-time with a one-line reason |
| Exact alarms | Free | `SCHEDULE_EXACT_ALARM` (denied by default on 14+ for new installs) | same | same | `canScheduleExactAlarms()`, explain, deep-link to settings, listen for `ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED`; fall back to inexact with a warning on the card. `setAlarmClock()` for alarm mode |
| Full-screen alarm | Free | `USE_FULL_SCREEN_INTENT` normal | 14+: check `canUseFullScreenIntent()`, guide to settings | same | Without it the heads-up notification still rings |
| Alarm ringing | Insistent notification on alarm channel, `USAGE_ALARM`, no service | same | same | same | Foreground service only if testing proves the notification cannot loop reliably (I will ask first) |
| Lock wallpaper | `SET_WALLPAPER`, `FLAG_LOCK` | same | same | same | Save original once, restore button, detect brand block |
| Lock notification | Public visibility, min-importance channel | same | same | same | Shows on lock screen only if user's lock screen notification setting allows |
| Lock screen widget | n/a | n/a | n/a | Some Pixels/tablets, mostly while charging (Android 16 QPR1+) | Do not opt out; test at that size; `PendingIntent` taps tested while locked. I will re-read the official docs in Phase 3 |
| Boot / time / zone | `BOOT_COMPLETED`, `TIME_SET`, `TIMEZONE_CHANGED`, `MY_PACKAGE_REPLACED` | same | same | same | One `RescheduleReceiver` rebuilds all alarms and the next WorkManager job |
| Battery kill | OEM dependent | same | same | same | One-time optional "Make reminders reliable" screen with OEM-aware deep links |
| Always-on display | Not possible | | | | Stated in app help text |

## 6. Widget size buckets (Glance `SizeMode.Responsive`)

Quote widget: **S** 110x40dp (about 2x1): one line, no poet. **M** 180x110dp (about 3x2): couplet plus poet. **L** 250x180dp (about 4x3): adds meaning. **XL** 250x250dp+: larger text, meaning, transliteration. `minWidth/minHeight` 110x40dp, `targetCellWidth/Height` 2x1, resizeMode `horizontal|vertical`, `previewLayout` on 12+, static preview image below.

Reminders widget: **S** next 1, **M** next 3, **L** next 5, each with time, streak and a plus button.

## 7. Widget font options

Only system families work in widgets: sans-serif, sans-serif-light, sans-serif-medium, sans-serif-condensed, serif, monospace, cursive. Plus size (S to XL), bold, italic, left/centre align. Live preview in the config screen.

Bundled fonts in widgets: not offered (Hindi uses the phone's Devanagari font).

## 8. Poets and sources planned

All public domain or original-text-only, each item stored with its source and licence note.

| Group | Poets | Sources |
|---|---|---|
| Urdu-origin poets (Hindi script + English meaning only) | Mirza Ghalib, Mir Taqi Mir, Allama Iqbal, Bahadur Shah Zafar, Momin Khan Momin, Mirza Sauda, Nazir Akbarabadi, Rumi (Persian original only) | Diwan-e-Ghalib, Kulliyat-e-Mir, Bang-e-Dra, Bal-e-Jibril, Masnavi |
| Hindi / Braj / Awadhi | Kabir, Rahim, Tulsidas, Meera Bai, Surdas, Bihari | Bijak, Rahim Dohavali, Ramcharitmanas, Vinay Patrika, Sursagar, Bihari Satsai |
| English / translations | Rabindranath Tagore (his own English Gitanjali, Stray Birds), Marcus Aurelius, Seneca, Epictetus, Swami Vivekananda, Thoreau, Emerson, Bible/Gita proverbs in public-domain wording | Gitanjali (1912), Stray Birds (1916), Meditations (public-domain translation), Letters from a Stoic |
| Proverbs | Old proverbs, Aesop, Tamil Thirukkural (public-domain translation) | |

Not used: Faiz, Jaun Elia, Gulzar, Rahat Indori, Javed Akhtar, modern translations. Meanings are written fresh by me in plain English and Hindi. I will leave out any line whose attribution I cannot verify. **Honest limit:** I have no internet access to the diwans in this session, so verification is from my own knowledge. I will mark the confidence in the content file and I recommend you spot-check a sample (Q10).

Target: about 300 items, roughly 75 English motivation, 75 Hindi dohe/quotes, 75 Hindi shayari (Devanagari), 40 poems/couplets, 35 Hinglish, each with 1 to 3 mood tags.

## 9. Risks

| Risk | Impact | Mitigation |
|---|---|---|
| OEMs (Xiaomi, Oppo, Vivo, Realme, Samsung) kill background apps or block lock wallpaper | Missed alarms or wallpaper not applied | Reliability guide, `setAlarmClock`, detect and report wallpaper block |
| Exact alarm permission denied | Late reminders | Detect, explain, inexact fallback with visible warning |
| Android 14+ full-screen intent off | No alarm page when locked | Check and guide; heads-up notification still rings |
| Insistent notification can be silenced by Do Not Disturb | Silent alarm | Alarm channel uses `USAGE_ALARM` which bypasses DND for alarms on most devices; document and test |
| Glance limitations (fonts, no blur, limited modifiers) | Widget looks simpler than app | Design widgets as translucent glass panels |
| Lock screen widget only on new Pixel/tablets | Many phones never show it | Wallpaper and notification layers cover the rest; be clear in app text |
| Wrong attribution or copyright in library | Legal / trust | Strict source list, drop uncertain lines, store source and licence |
| Free OpenRouter models change or throttle | AI stops working | Editable model names, 15 s timeout, rate limit, local fallback |
| Cannot test on emulators in this session | Bugs found late | Unit tests for all pure logic; you run each phase's test list; I give exact steps |
| DST and time zone edge cases in repeats | Reminders fire wrong hour | Store local time + zone rule, compute with `java.time`, test across DST |
| Debug-signed APK only | Not for Play Store | Fine for sideloading; no keystore to manage |

## 10. Phase outline

0 Plan (this file) → 1 Setup and design system → 2 Library, own quotes, mood → 3 Widget, lock screen, notification → 4 Reminders → 5 Streaks, reminders widget, settings → 6 Optional AI → 7 Polish, tests, release APK. I stop after each phase and wait for "next phase".

## 11. Questions for you

See the chat reply. Your answers get folded into this file before Phase 1.

## Phase 1 result (13 Dec 2026)

- Toolchain: AGP 9.5.3, Gradle 9.9.4 (wrapper), Kotlin 2.5.0, Compose BOM 2026.12.00, Material 3 1.5.0, Navigation 2.10.2. compileSdk 37.2 (Compose 1.13 requires 37.1+), targetSdk 37, minSdk 26.
- Release APK with R8 and resource shrinking: about 1.7 MB, debug-signed, installs directly.
- Dependencies so far: Compose (ui, foundation, material3, core icons), Activity Compose, Navigation Compose, Lifecycle runtime compose, Core KTX, LeakCanary (debug only, to catch memory leaks).
- Not verified here: how it looks and runs on a device. No emulator exists in this container.
