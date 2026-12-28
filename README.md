<div align="center">

<img src="docs/media/logo.svg" alt="SleepWell" width="96" height="96">

# SleepWell

**Fall asleep to anything. Wake up to something kind.**

A free, ad-free sleep timer for Android. It fades your music, podcast or show out, pauses playback and locks the phone, then wakes you with an alarm you chose. A small animated companion keeps you company. No account, no ads, and no internet use unless you turn on automatic updates.

[**Website**](https://well-noted.github.io/SleepWell/) · [**Download the APK**](https://github.com/well-noted/SleepWell/releases/latest/download/SleepWell.apk) · [Install guide](#install) · [Build from source](#option-2-build-it-yourself)

<br>

<img src="docs/media/timer-demo.gif" alt="Dragging the dial, starting the timer, and the companion putting on its headphones" width="250">&nbsp;&nbsp;&nbsp;<img src="docs/media/sleep-stats.png" alt="Seven nights of sleep as a bar chart" width="250">&nbsp;&nbsp;&nbsp;<img src="docs/media/alarms.png" alt="Three wake-up alarms" width="250">

<sub>The timer &nbsp;·&nbsp; Sleep charts &nbsp;·&nbsp; Alarms. Recorded from the real app on an Android emulator.</sub>

</div>

---

## Why SleepWell

Plenty of sleep timers exist. Most are buried in ads, ask for the internet, or quietly fail when the phone dozes. SleepWell does one job properly, then adds the pieces around it that a night actually needs.

- **One dial.** Drag the knob around the ring for 1 to 120 minutes. It remembers your last choice. **+10** adds ten minutes from the app or the notification, even on the lock screen.
- **Fade, then stop.** The media volume steps down over 5 to 120 seconds, playback is paused, and your volume is restored so tomorrow's first song isn't silent.
- **Stops any player.** Spotify, YouTube, podcast apps, Jellyfin and other video players.
- **Locks the phone** when the timer ends (optional). Fingerprint and face unlock keep working.
- **Works with the screen off,** in Doze, and after you swipe the app away.
- **Wake-up alarms.** As many as you like, each with its own days, label and tone. They ring on silent, can use sound, vibration or both, can be skipped from a notification ten minutes before, and are restored after a restart.
- **Sleep tracking** (optional). After the timer ends, SleepWell records when you wake and counts phone pickups overnight. Charts show time asleep and your schedule; edit or add nights; export to Excel, CSV or JSON. It stays on the phone.
- **A companion.** Six little characters (Pillo, Wispy, Puff, Hoot, Twinkle, Moony) that settle in with popcorn or headphones, grow drowsy as the timer ends, sleep, and celebrate when you wake. Optionally they stay on screen over other apps.
- **Your colours.** Built-in themes (Midnight, Twilight, Lavender, Deep Ocean and more) or choose every colour with the wheel.
- **Automatic updates** (optional, off by default). Checks GitHub for a new release when you open the app, at most daily, downloads it and asks you to install.
- **No ads, no tracking.** No analytics, no crash reporting, no account. The internet is used only for updates, and only if you turn them on.

Requires Android 10 or newer. Made for, and used on, a Samsung Galaxy running One UI.

## Screenshots

<table>
  <tr>
    <td align="center"><img src="docs/media/dial.png" width="200" alt="The dial set to 30 minutes"><br><sub><b>Dial</b><br>1 to 120 minutes</sub></td>
    <td align="center"><img src="docs/media/timer-running.png" width="200" alt="A running timer with Stop and +10"><br><sub><b>Counting down</b><br>Stop and +10</sub></td>
    <td align="center"><img src="docs/media/sleep-stats.png" width="200" alt="Sleep charts"><br><sub><b>Sleep</b><br>charts and averages</sub></td>
    <td align="center"><img src="docs/media/alarms.png" width="200" alt="The alarms list"><br><sub><b>Alarms</b><br>days, labels, skip</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/media/themes.png" width="200" alt="The theme picker"><br><sub><b>Themes</b><br>or your own colours</sub></td>
    <td align="center"><img src="docs/media/theme-ocean.png" width="200" alt="The Deep Ocean theme"><br><sub><b>Deep Ocean</b><br>one of the themes</sub></td>
    <td align="center"><img src="docs/media/settings-companion.png" width="200" alt="Companion, sleep and alarm settings"><br><sub><b>Companion</b><br>and sleep settings</sub></td>
    <td align="center"><img src="docs/media/settings.png" width="200" alt="Fade, lock and appearance settings"><br><sub><b>Settings</b><br>fade, lock, colour</sub></td>
  </tr>
</table>

The [website](https://well-noted.github.io/SleepWell/) has a live companion you can poke, start a timer with, and put to sleep.

## Install

SleepWell isn't on the Play Store. You install the APK yourself ("sideloading").

### Option 1: download the APK

1. On your phone, download **[SleepWell.apk](https://github.com/well-noted/SleepWell/releases/latest/download/SleepWell.apk)**
   (always the latest version; older ones are on the
   [Releases](https://github.com/well-noted/SleepWell/releases) page).
2. Open the downloaded file. If Android asks, allow your browser or Files app to
   **install unknown apps**, then tap **Install**.
3. Open SleepWell and follow the [first-launch setup](#first-launch-setup).

### Option 2: build it yourself

You need the current stable [Android Studio](https://developer.android.com/studio) with the
**Android 17 (API 37)** SDK installed (Tools → SDK Manager).

1. Clone the repository:

   ```bash
   git clone https://github.com/well-noted/SleepWell.git
   ```

2. In Android Studio, choose **File → Open**, select the `SleepWell` folder, and wait for Gradle
   sync to finish.
3. Turn on USB debugging on your phone (see below) and plug it in.
4. Pick your phone in the device list in the toolbar and press **Run ▶**.

Or from a terminal in the project folder (needs JDK 17+ and the Android SDK):

```bash
./gradlew assembleDebug
```

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

On Windows, use `gradlew.bat` instead of `./gradlew`.

To build a signed release APK (`./gradlew assembleRelease`), create a `keystore.properties` file
in the project folder with `storeFile`, `storePassword`, `keyAlias` and `keyPassword` for your own
signing key. Without it, the release APK is unsigned. Note that an APK signed with a different key
can't install over the official one; uninstall first.

#### Turning on USB debugging (Samsung)

1. **Settings → About phone → Software information**, tap **Build number** seven times and
   enter your PIN.
2. **Settings → Developer options** (now at the bottom of Settings) → switch on **USB debugging**.
3. Connect the phone by USB and tap **Allow** on the "Allow USB debugging?" prompt.

If Windows doesn't see the phone, install the
[Samsung USB driver](https://developer.samsung.com/android-usb-driver).

## First-launch setup

The first time you open SleepWell, it walks you through each permission in turn. You can skip
any step and come back later from **Settings** (the gear icon), which shows the status of each
one with a button to fix it.

1. **Notifications**: allow, so you get the countdown with +10 and Stop.
2. **Alarms & reminders**: switch on for SleepWell, so the timer ends on time while the phone
   is idle.
3. **Battery**: choose **Allow**, so Android doesn't put SleepWell to sleep mid-timer.
4. **Lock the phone** (optional): switch on the **SleepWell Lock** accessibility service. If it
   won't switch on, see the next section.

### Allowing restricted settings (needed to lock the phone)

If you installed SleepWell from an APK file, Android 13 and newer block it from using an
accessibility service until you allow it. The SleepWell Lock switch will be greyed out, or you'll
see a "Restricted setting" message. To allow it:

1. Try to switch on **SleepWell Lock** once (Settings → Accessibility → Installed apps →
   SleepWell Lock) and dismiss the "Restricted setting" message. The next option only appears
   after this.
2. Open **Settings → Apps → SleepWell**. In SleepWell, **Settings → Open app info** gets you
   there directly.
3. Tap **⋮** (top right) → **Allow restricted settings**, and confirm with your PIN or
   fingerprint.
4. Go back to **Settings → Accessibility → Installed apps → SleepWell Lock** and switch it on.
5. Back in SleepWell, the **Lock the phone** toggle is now on.

<p align="center">
  <img src="docs/screenshots/allow-restricted-settings.webp" width="260" alt="Android Help steps for Allow restricted settings">
</p>

If you installed with `adb` or from Android Studio, you won't need this step.

The lock service does one thing: lock the screen when the timer ends. It receives no events
and can't read what's on screen. Android still shows its standard "full control" warning,
because that warning is the same for every accessibility service.

### Samsung battery settings

One UI is aggressive about stopping background apps. In **Settings → Battery → Background usage
limits**:

- Make sure SleepWell is **not** in **Sleeping apps** or **Deep sleeping apps**.
- Add SleepWell to **Never sleeping apps**.

Also check **Settings → Apps → SleepWell → Battery** is set to **Unrestricted**.

## Using it

1. Drag the knob to the number of minutes you want.
2. Press ▶. The ring shrinks as the timer counts down.
3. Press **+10** to add ten minutes, or ■ to cancel. Both are also in the notification.

When the timer ends, SleepWell:

1. fades the media volume to zero over the fade length (if fade is on),
2. pauses playback,
3. puts the volume back to where it was,
4. locks the phone (if locking is on),
5. clears the notification, and starts recording the night (if sleep tracking is on).

In the morning, an alarm (or a tap on your companion, or **I'm up** in the notification) ends the night's record.

## Permissions

| Permission | Why |
|---|---|
| Notifications (`POST_NOTIFICATIONS`) | The countdown with +10 and Stop, the sleep-tracking notice and the upcoming-alarm notice. Without it the timer still works. |
| Foreground service (`FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`) | Keeps the countdown, sleep tracking and alarm running with the screen off and the app swiped away. |
| Wake lock (`WAKE_LOCK`) | Keeps the processor (not the screen) awake only while a timer runs, so it ends on time. |
| Alarms & reminders (`SCHEDULE_EXACT_ALARM`) | Ends the timer and rings wake-up alarms on time. |
| Battery optimization (`REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`) | Lets SleepWell open the "stop optimizing battery usage?" prompt for itself. |
| Display over other apps (`SYSTEM_ALERT_WINDOW`) | Optional. Keeps the companion on screen while a timer runs or you sleep. |
| Full-screen intent (`USE_FULL_SCREEN_INTENT`) | Shows the alarm screen when the phone is locked. |
| Vibrate (`VIBRATE`) | Alarm vibration. |
| Run at startup (`RECEIVE_BOOT_COMPLETED`) | Reschedules your alarms after a restart. |
| Internet (`INTERNET`) | Only for automatic updates, if you turn them on. |
| Install apps (`REQUEST_INSTALL_PACKAGES`) | Opens Android's installer for a downloaded update. You confirm each one. |
| Accessibility service (optional) | Locks the screen when the timer ends. Nothing else. |

SleepWell sends none of your data anywhere. With automatic updates on, it contacts GitHub to check for and download new releases, so GitHub sees your IP address. Sleep history is stored in the app's private storage; deleting it in the app removes it.

## How it works

<details>
<summary>Technical details</summary>

- **Stopping playback**: SleepWell takes permanent media audio focus, which makes
  well-behaved players pause, and also sends a media "pause" key to whatever is playing. It then
  waits until Android reports that nothing is playing before restoring the volume. If something
  keeps playing, the volume stays at zero (rather than blasting audio while you sleep) and is
  restored the next time you open SleepWell.
- **Locking**: uses an accessibility service's `GLOBAL_ACTION_LOCK_SCREEN`, which locks like the
  power button. The alternative, Device Admin's `lockNow()`, forces PIN entry on the next unlock
  (no fingerprint or face) and has to be deactivated before you can uninstall the app.
- **Staying on time**: the countdown runs in a foreground service (type `specialUse`, since none
  of the standard types fit a sleep timer) with a partial wake lock. Exact alarms at the fade
  start and end restart it if the system kills it. The timer is stored as an end time, not a
  tick count, so rotation and restarts don't lose or skew it.
- **Sleep estimates**: a night starts when the timer ends and finishes when you wake, so figures are
  estimates, not measurements. Phone pickups during the night are counted from screen unlocks.
- **Linking from other apps**: the JSON export starts with `"format": "sleepwell-sessions"` and
  `"version": 1`, and each night has an `id` (its start time in epoch milliseconds).
  `sleepwell://night/<id>` opens that night's details; an id that no longer exists (deleted, or
  its start time edited) opens the sleep stats instead. Web pages can't open the link.
- **The companion**: each character is a set of 400 px WebP frames plus generated in-betweens. The
  app picks a resting pose from what is happening (idle, settling in, winding down, asleep,
  celebrating) and plays one-off reactions for taps, opening the app and stopping a timer. The rules
  are pure Kotlin and unit tested.
- **Code layout**: `timer/` and `sleep/` (pure maths, unit tested), `character/` (animation rules and
  packs), `service/` (foreground services, alarms, playback stopping, notifications), `overlay/`
  (companion over other apps), `lock/` (accessibility service), `theme/` and `ui/` (Compose screens).
- **Tests**: unit tests run with `./gradlew testDebugUnitTest`. A manual checklist for the phone
  is in [TESTING.md](TESTING.md).

</details>

## Website

The project site lives in [`site/`](site) (plain HTML, CSS and JavaScript, no build step) and shares its
screenshots with this README through [`docs/media/`](docs/media). The companion on the page is driven by
the same frame sets and rules as the app. To preview it locally:

```bash
cp -r docs/media site/media
cd site && python -m http.server 8000
```

## Roadmap

- [ ] **Custom +10**: set the amount the extend button adds (for example +5 or +15).
- [ ] **Past 120 minutes**: keep dragging around the dial for a second lap beyond 120.

Suggestions and pull requests are welcome.

## License

[MIT](LICENSE) © 2026 Thomas E. Tuoti ([@well-noted](https://github.com/well-noted))
