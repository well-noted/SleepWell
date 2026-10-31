<p align="center">
  <img src="docs/logo.svg" width="128" height="128" alt="SleepWell logo">
</p>

<h1 align="center">SleepWell</h1>

<p align="center">
  A simple, ad-free sleep timer for Android.<br>
  Fall asleep to music, podcasts or a show. SleepWell fades the sound out, pauses playback and can lock your phone.
</p>

<p align="center">
  <a href="https://github.com/well-noted/SleepWell/releases/latest/download/SleepWell.apk"><b>⬇ Download SleepWell.apk</b></a>
</p>

<p align="center">
  <img src="docs/screenshots/dial.webp" width="260" alt="Setting the timer on the dial">
  &nbsp;&nbsp;
  <img src="docs/screenshots/running.webp" width="260" alt="Timer counting down with Stop and +10">
</p>

## Features

- **Dial**: drag the knob around the ring to choose 1–120 minutes. SleepWell remembers your
  last duration.
- **Fade out**: lowers the media volume gradually before the timer ends (on by default, 30 s,
  adjustable from 5 to 120 s).
- **Stops any player**: Spotify, YouTube, podcast apps, Jellyfin and other video players.
- **Restores your volume** afterwards, so the next session isn't silent.
- **Locks the phone** when the timer ends (optional). Fingerprint and face unlock keep working.
- **+10 minutes** from the app or the notification, even from the lock screen.
- **Live countdown notification** with +10 and Stop buttons.
- **Works with the screen off**, in Doze, and after you swipe the app away.
- **No ads, no tracking, no internet.** SleepWell doesn't request network access, has no
  analytics or crash reporting, and needs no account.

Requires Android 10 or newer. Made for, and used on, a Samsung Galaxy running One UI.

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
5. clears the notification.

## Permissions

| Permission | Why |
|---|---|
| Notifications (`POST_NOTIFICATIONS`) | The countdown notification with +10 and Stop. Without it the timer still works, with no notification. |
| Foreground service (`FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`) | Keeps the countdown running with the screen off and the app swiped away. |
| Wake lock (`WAKE_LOCK`) | Keeps the processor (not the screen) awake only while a timer runs, so it ends on time. |
| Alarms & reminders (`SCHEDULE_EXACT_ALARM`) | Backup alarms that restart the timer on time if Android stopped it. |
| Battery optimization (`REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`) | Lets SleepWell open the "stop optimizing battery usage?" prompt for itself. |
| Accessibility service (optional) | Locks the screen when the timer ends. Nothing else. |

SleepWell has no internet permission and sends nothing anywhere.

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
- **Code layout**: `timer/` (pure timer maths, unit tested), `service/` (foreground service,
  alarms, playback stopping, notification), `lock/` (accessibility service), `ui/` (Compose
  screens).
- **Tests**: unit tests run with `./gradlew testDebugUnitTest`. A manual checklist for the phone
  is in [TESTING.md](TESTING.md).

</details>

## Roadmap

- [ ] **Colour customization**: choose the dial colours and gradient.
- [ ] **Custom +10**: set the amount the extend button adds (for example +5 or +15).
- [ ] **Past 120 minutes**: keep dragging around the dial for a second lap beyond 120.

Suggestions and pull requests are welcome.

## License

[MIT](LICENSE) © 2026 Thomas E. Tuoti ([@well-noted](https://github.com/well-noted))
