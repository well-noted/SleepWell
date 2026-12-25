# Manual test checklist

Run these on the phone after installing a new build. Use short timers (1–2 minutes) unless a
test says otherwise. Before starting, set your media volume to a level you'd recognise (for
example 8 of 15), so you can tell whether it was restored.

**Setup (once)**

- [ ] Settings → Lock (accessibility service) shows **On** after you enable SleepWell Lock.
- [ ] Settings → Alarms & reminders shows **Allowed**.
- [ ] Settings → Battery optimization shows **Not optimized**.
- [ ] One UI: SleepWell is in **Never sleeping apps** and not in Sleeping or Deep sleeping apps.

## Playback

- [ ] **Spotify stops.** Play a song in Spotify, start a 1-minute timer with fade on. The volume
      steps down over the last 30 s, Spotify pauses at 0:00, and its notification shows it paused.
- [ ] **Jellyfin video stops.** Play a video in Jellyfin (full screen, then repeat with the
      Jellyfin app in the background or picture-in-picture). It pauses when the timer ends.
- [ ] **Podcast app stops.** Same test with your podcast app (Pocket Casts, AntennaPod, etc.).
      It pauses and doesn't resume on its own a few seconds later.
- [ ] **YouTube stops** (bonus). Same test with a YouTube video.
- [ ] **Volume is restored afterwards.** After each of the tests above, press a volume key: the
      media volume is back at your starting level, not 0.
- [ ] **Fade off.** Turn fade off in Settings, run a 1-minute timer. Volume stays the same until
      0:00, then playback pauses.
- [ ] **Fade length.** Set fade to 60 s, run a 2-minute timer. The fade begins at 1:00 remaining.

## Locking

- [ ] **Locks with the toggle on.** Lock toggle on, start a 1-minute timer, leave the phone
      unlocked on the home screen. At 0:00 the screen turns off and the phone is locked.
- [ ] **Fingerprint/face still works.** After that lock, unlock with fingerprint or face (no PIN
      demanded).
- [ ] **Doesn't lock with the toggle off.** Lock toggle off, repeat. The screen stays on and
      unlocked when the timer ends.
- [ ] **Lock toggle on without the permission.** With the lock toggle on, go to Settings →
      Accessibility → Installed apps → SleepWell Lock and switch it off. Open SleepWell: the main
      screen shows an orange warning, and Settings shows the "Locking is on, but…" message with a
      button. Run a 1-minute timer: playback still stops, the phone doesn't lock, and a "The phone
      wasn't locked" notification appears.
- [ ] **Turning lock on from scratch.** With the service off and the toggle off, tap the toggle:
      an explanation appears, then the accessibility screen opens. Enable SleepWell Lock, press
      Back to SleepWell: the toggle is now on.

## Notification

- [ ] **Countdown.** While a timer runs, the notification shows a live countdown and "Ends at …",
      and appears on the lock screen.
- [ ] **+10 from the notification while locked.** Start a 2-minute timer, lock the phone, tap
      **+10** on the lock-screen notification (without unlocking). The countdown jumps by
      10 minutes and "Ends at" moves 10 minutes later. Unlock and open the app: it shows the same
      remaining time.
- [ ] **+10 during the fade.** With 15 s left (fade under way, volume dropping), tap +10. The
      volume goes back to where it was and the fade starts again 30 s before the new end.
- [ ] **+10 in the app.** The in-app +10 button does the same as the notification's.
- [ ] **Stop from the notification.** Tap **Stop**: the notification disappears, playback keeps
      going, the volume is unchanged (or restored if the fade had started), and the app shows the
      dial again.
- [ ] **Tap the notification** opens SleepWell.

## Reliability

- [ ] **Fires on time after 15+ minutes with the screen off.** Play a podcast, start a
      20-minute timer, note the "Ends at" time, turn the screen off and leave the phone alone
      (unplugged, so it can go into Doze). Playback stops within a few seconds of the end time.
- [ ] **App swiped away mid-timer.** Start a 3-minute timer, open Recents, swipe SleepWell away.
      The notification stays and the timer ends on time and stops playback.
- [ ] **After "Force stop"** (optional, harsh). Start a 3-minute timer, App info → Force stop.
      Android cancels everything, including alarms; open SleepWell again and it resumes the
      timer from the stored end time.
- [ ] **Rotation.** Rotate the phone while a timer runs; the countdown carries on unchanged.

## Permissions and first run

- [ ] **First-launch walkthrough.** Clear the app's data and open SleepWell. It asks for
      notifications, then opens Alarms & reminders, then the battery prompt, then offers the lock
      service, one after another as you come back. Steps already granted are skipped, and it
      doesn't run again on the next launch.
- [ ] **Notification permission denied.** Clear the app's data (or reinstall), start a timer and
      choose **Don't allow**. The timer still starts, counts down in the app and stops playback,
      with no notification. Settings shows Notifications **Blocked** and **Open** goes to the
      app's notification settings. The prompt isn't shown again on the next start.
- [ ] **Exact alarms denied.** In Settings → Apps → Special access → Alarms & reminders, turn
      SleepWell off. The main screen shows a warning; Settings → Open takes you back to that page.
- [ ] **Last duration remembered.** Set 47 minutes, start, stop. Swipe the app away (or restart
      the phone) and reopen: the dial shows 47. A fresh install opens at 30.

## Links from other apps

- [ ] **Night link.** Export JSON from Sleep stats and copy one session's `id`. Run
      `adb shell am start -a android.intent.action.VIEW -d "sleepwell://night/<id>"`: that
      night's details open, and Back goes to Sleep stats. Works with SleepWell closed and open.
- [ ] **Unknown night.** The same command with an id that isn't in the export opens Sleep stats.
