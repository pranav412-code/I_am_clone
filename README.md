# Aura — Daily Affirmations

A mindset Android app that delivers personalized daily affirmations based on user goals (confidence, gratitude, health, love, success, calm). Full-screen swipeable card UI, exact-time push notification reminders, favorites collection with custom folders, streak tracker with calendar, and on-device text-to-speech.

Built as an offline-first Kotlin + Jetpack Compose app inspired by *I Am – Daily Affirmations*, *Motivation – Daily Quotes*, and *Innertune Affirmations*.

## Features

### Core
- **6 personalized categories** — Confidence, Gratitude, Health, Love, Success, Calm (72 hand-curated affirmations)
- **Personalization logic** — 70% selected categories, 30% discovery interleave, anti-repeat against last streak day
- **Full-screen VerticalPager cards** — vibrant gradients, animated particles, double-tap to favorite, lazy append near deck end
- **Exact daily push notifications** — `AlarmManager.setExactAndAllowWhileIdle`, Doze-immune, re-arms tomorrow + on boot + on timezone change
- **Favorites with custom folders** — tap row to jump to that affirmation on Home, dynamic folder list, per-folder count badges
- **Streak tracker with calendar** — flame card, today/checked day highlights, recently-saved daily log, "Saved to today's streak" snackbar
- **On-device TTS** — `TextToSpeech` engine, animated waveform, male/female voice selection (Google TTS heuristic)

### UX
- **Dual theme** — Dusk (dark purple + gold) / Dawn (cream + pink)
- **Haptic feedback** toggleable
- **Reset Profile** wipes all data + restarts onboarding
- **Edit reminder** — pencil icon on each alarm row, pre-fills picker, cancels old alarm + reschedules
- **Quick presets** in alarm picker — Dawn / Morning / Noon / Evening / Night
- **Live "Next fire" preview** in alarm picker
- **Notification permission status** in Settings with rationale-aware deep-link
- **Exact alarm permission** status + one-tap settings open

### Privacy
- **Zero network** — no `INTERNET` permission, no analytics, no SDKs
- **Local-only storage** — Room SQLite in app-private sandbox (`/data/data/.../databases/aura_database`)
- **No LLM** — hardcoded affirmation library, deterministic shuffling
- **Disappears on uninstall** — no cloud sync

## Tech Stack

| Layer | Tech |
|---|---|
| Language | Kotlin 2.2.10 |
| UI | Jetpack Compose (BOM 2024.09) + Material3 |
| State | StateFlow / SharedFlow + collectAsStateWithLifecycle |
| Persistence | Room 2.7.0 + KSP 2.3.5 |
| Notifications | `AlarmManager` + `BroadcastReceiver` + `NotificationCompat` |
| Build | AGP 9.1.1, Gradle 9.3.1 |
| Min SDK | 24 (Android 7.0) |
| Target SDK | 36 |
| Tests | Roborazzi 1.59.0 (snapshot harness ready) |

## Architecture

```
MainActivity
   ├─► AuraDatabase ─► AuraDao (Room)
   ├─► AuraRepository (Flow-based)
   ├─► NotificationScheduler ─► AlarmManager
   └─► AuraViewModel (factory-injected)
            ├─► StateFlows (deck, favorites, reminders, streak, settings, events)
            ├─► TTS engine + voice selection
            └─► Pin/append deck logic

AuraApp (Compose root)
   ├─► AuraApplication (channel setup, lazy services)
   ├─► Scaffold w/ SnackbarHost + BottomNav
   └─► Screens: Onboarding | Home | Explore | Favorites | Streak | Settings

Receivers
   ├─► ReminderAlarmReceiver — fires notification + reschedules tomorrow
   ├─► BootRescheduleReceiver — re-arms on BOOT_COMPLETED / MY_PACKAGE_REPLACED
   └─► TimezoneChangeReceiver — reconciles on TZ / locale change
```

## Run Locally

**Prerequisites**
- [Android Studio](https://developer.android.com/studio) (Ladybug Feature Drop or newer recommended for AGP 9.x)
- JDK 21+ (bundled with Android Studio JBR works)
- An Android device or emulator (API 24+)

### Steps

1. **Clone**
   ```bash
   git clone <your-fork-url>
   cd 8x_engineer
   ```

2. **Open in Android Studio**
   - Launch Android Studio.
   - **File → Open** → select the project root directory.
   - Wait for Gradle sync. Allow Android Studio to fix any incompatibilities it offers (`File → Sync Project with Gradle Files` if needed).

3. **Configure SDK location** (auto-handled by Studio in most cases)
   - If prompted, point to the Android SDK directory (`File → Project Structure → SDK Location`).

4. **Pick a run target**
   - **Emulator**: `Tools → Device Manager → Create Virtual Device` → pick Pixel 7 or similar → API 33+ image recommended for full notification + exact alarm flow.
   - **Physical device**: enable Developer Options + USB Debugging on the device, plug it in, allow the RSA prompt.

5. **Run**
   - Click the green ▶ Run button (or `Shift+F10`).
   - Studio will assemble `:app:debug`, install the APK, and launch `MainActivity`.

### CLI alternative

```bash
# Build debug APK
./gradlew :app:assembleDebug

# Install on connected device
./gradlew :app:installDebug

# Launch
adb shell am start -n com.aistudio.aura.vbxmzp/com.example.MainActivity
```

### First-launch flow

1. App lands on Onboarding step 1 — enter name (required, button disabled until non-empty).
2. Step 2 — pick at least one focus category.
3. Step 3 — set daily reminder time (any minute 0-59).
4. Android 13+ will prompt for `POST_NOTIFICATIONS` — grant for notifications to fire.
5. App settles on Home with personalized deck.
6. (Optional) Settings → Voice → pick Male / Female / Default if multiple TTS voices installed.
7. (Optional) Settings → Notifications panel → tap "Enable" next to Exact alarms if Android 12+ blocks them.

### Debug logging

Watch the notification pipeline:

```bash
adb logcat -s NotificationScheduler ReminderAlarmReceiver AffirmationNotifier BootRescheduleReceiver TimezoneChangeReceiver
```

### Reset for testing

```bash
adb shell pm clear com.aistudio.aura.vbxmzp
```
Or in-app: **Settings → Reset Profile → Wipe & Restart**.

## Project Structure

```
app/
  src/main/
    java/com/example/
      MainActivity.kt
      data/                       # Room entities, DAO, repository, affirmation library
      notification/               # Application class, channels, notifier, scheduler, receivers
      ui/                         # Compose UI (AuraUi.kt + theme/)
      viewmodel/                  # AuraViewModel + factory
    res/                          # drawables, themes, strings, manifest
ai-logs/                          # Conversation + build logs (development trail)
gradle/libs.versions.toml         # Version catalog
```

## Permissions Declared

| Permission | Reason |
|---|---|
| `VIBRATE` | Haptic feedback on taps and swipes |
| `POST_NOTIFICATIONS` | Daily reminder notifications (Android 13+) |
| `RECEIVE_BOOT_COMPLETED` | Re-arm alarms after reboot |
| `WAKE_LOCK` | Brief wakeup when alarm fires |
| `USE_EXACT_ALARM` | Fire reminders at exact user-set time (Android 13+) |
| `SCHEDULE_EXACT_ALARM` | Fallback for Android 12 only |

No `INTERNET`, no storage, no location, no camera.

