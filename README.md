# Still 1.0.0

Still is a text-only Android home launcher. It uses platform views and Java, runs on Android 8.0 or newer, and requests no internet permission. The launcher, app drawer and settings work without timer access.

[Download the latest APK from Releases](https://github.com/sunhithsunder/Still/releases/latest). Install over the previous signed version to keep your settings.

## Still 1.0.0

Home wallpapers now extend behind the status bar. Choose **Settings → Visibility → Status bar** to show or hide the icons. Still estimates the brightness behind the icons and adjusts their colour. With system wallpaper, it uses Android’s reported wallpaper colour where available. The foreground layout keeps space for the status bar, camera cutout and navigation controls.

Install **Still-1.0.0.apk** over Still 1.0 to keep your settings.

## Still 1.0

Your existing solid background stays in place after upgrading. To try a wallpaper, hold empty space, open **Settings → Wallpaper** and choose a source. Changes save to the active profile. **Use appearance** restores your base theme. Still never changes the Android system wallpaper.

### Wallpapers

- **Source** offers Android’s system wallpaper, a custom solid colour, AMOLED black, two-colour gradients, local photos and three original landscapes. Gallery import uses the Android file picker and saves a resized copy in Still. The file limit is 48 MB. Replacing the last reference removes that copy. The original stays in your gallery.
- **Frame** lets you pinch, drag, flip, lock positioning and choose Fill, Fit or Centre. Rotate the phone to set the other orientation. Zoom and offsets are independent for each orientation.
- **Tone** includes blur, brightness, saturation, contrast, grayscale, dark overlay, temperature, vignette and film grain. Changes appear in the preview.
- **Text** offers automatic colour, shadows, a gradient behind favourites and local blur. Contrast warnings use a sample behind each label. Check actual readability on detailed photos. Switch automatic colour off to keep your manual text colours.
- **FX** includes duotone, sepia, faded film, cool print, pixelation and subtle tilt parallax. Parallax needs a gravity sensor and pauses in battery saver. For clock depth, choose **Trace foreground** and draw one continuous outline around a subject overlapping the clock. The outline closes when you lift your finger.
- Android renders its own wallpaper directly, so the preview shows part of it. System backgrounds support overlays and estimated text colour. Use a photo or a built-in landscape for positioning, filters, local blur, depth and parallax.

### Home and drawer

- **Gestures** adds lock screen, notifications, hold actions, per-direction sensitivity and three system haptic patterns. Lock and notifications use the optional accessibility service. Lock needs Android 9 or newer. Haptic feel varies by phone. A customised hold keeps Settings available.
- **App drawer** adds alphabet jump, numeric positions, named categories, search-only mode and optional single-result launch after 700 ms. Holding an app lets you edit its order, category and opening reminder.
- **Live preview** adds fine offsets and numeric font weights on Android 9 and up. **Favourites → Space after** adjusts individual gaps. **Styles** saves local appearance presets and schedules the light and dark base themes independently of wallpaper.
- **Accessibility** adds high contrast and left or right alignment. Home exposes Settings and All apps as accessibility actions. Use **Search settings**, **Permissions** and **Diagnostics** to find controls, check access, replay setup or reset a section.

### Focus and privacy

**Strict focus** can lock timer changes during a temporary profile session, delay deletion and require a hold to Ignore. Emergency access grants five minutes. You can also end focus early. These are voluntary limits. Opening reminders apply to launches from Still.

**Privacy** protects Settings and hidden app lists using Android biometrics or the device screen lock. Android 8 uses the screen lock. The protection applies inside Still. Other launchers, notifications, Recents and system settings may still reveal apps. An enabled screen lock is required.

New **Backup and restore** exports require a password of at least ten characters. Still uses PBKDF2-HMAC-SHA256 and AES-256-GCM. Keep the password safe. Older unencrypted 0.9 backups still import. Gallery images, local style presets, access grants and lock preferences are excluded. Restoring replaces all profiles, removes local wallpaper photo copies and resets current timer counts. Recorded reports and gallery originals are kept.

### Verification

The release build and automated JVM checks cover rule calculations, simulated app preferences and touch bounds, wallpaper settings, image smoothing and backup round-trips. No physical phone or emulator was available for this build. Verify upgrades, rendering, permissions, battery use, gesture behaviour and timer enforcement on your own device before relying on them.

## Changes in 0.9

Version 0.9 combined the planned 0.4 and 0.5 features. It used solid backgrounds only. Hold empty space to open Settings.

### Profiles

Your existing setup becomes **Everyday**. In **Settings → Profiles**, create a profile or duplicate one, activate it and choose its favourites, aliases, hidden apps, Home visibility and timer rules. Each profile has independent time budgets. Duplicates start with fresh counts and no schedule. Appearance, gesture assignments, Ignore preferences and optional reports are shared.

- Assign **Switch profile** to a gesture for quick changes.
- Select **Schedule** inside a profile, choose the start days and times, then enable **Follow schedules**. Overnight schedules continue into the following day. The most recent start wins overlaps. Later profiles win a tie.
- A manual choice becomes the fallback outside scheduled hours and overrides an active schedule until the next boundary. **Start temporary focus** takes priority until its expiry, then resumes the schedule or fallback. End it early from Profiles.
- Still checks schedules on return to Home, while the launcher is visible and during app use when the timer service is enabled. No separate alarm permission is required.

### Appearance and playback

**Settings → Live preview** lets you style the clock, date, favourite names and battery text separately. Select a position, alignment, typeface, weight, spacing, size, opacity and colour. Choose a swatch or enter a six-digit hex value. Clear the value to reset it. Try Classic, Wide, Dotted, Stacked or Seconds for the clock. Manage imported TTF and OTF files under **Appearance → Imported fonts**. Each file can be up to 5 MB. Transitions are optional.

**Visibility → Music controls** adds track and artist text and the available playback controls for an active player. It is off by default. Review the notification access explanation under **Media access** before granting the separate Android permission. Still uses media sessions for playback and does not store notification contents. Turning off the controls hides them. Revoke access separately in Android Settings. Blank mode hides the controls.

### Backup and restore

Use **Settings → Backup and restore** to save a .still file with profiles, schedules, timer rules, imported fonts and appearance settings. The 0.9 file is unencrypted and includes hidden app names and any Ignore phrase. Keep it private and restore only trusted backups. The file limit is 24 MB including up to 64 fonts. Restoring replaces settings and resets current timer counters. Usage reports, tracking preferences and Android permissions stay on the device. Temporary overrides are excluded.

## Changes in 0.3.0

Open **Settings → Digital wellbeing**. New rules and tracking are opt-in. You can keep using Still with just the existing home screen.

- **App timers** supports daily allowances by weekday, weekly budgets, session lengths, cooldowns, daily open counts and recurring blocks. Pick days and start and end times for a block. A Monday block from 22:00 to 07:00 ends on Tuesday morning. Block times use the phone’s local clock. Daily limits follow the chosen reset hour. Weekly limits reset on Monday at that hour.
- **Shared timers** lets you create a named daily allowance for several apps. Add members using Choose apps. An app belongs to at most one group. Usage counts toward both individual and shared limits from the time the app joins. The first applicable limit wins. Delete a group to keep just the individual timers.
- **Session limits** count active time between visits. A cooldown starts each time you leave an app, even if you leave early. Adding a session limit initially sets a five-minute cooldown when none is set. You can adjust it or turn it off. The final permitted open remains usable. An additional visit is blocked.
- **Ignore settings** lets you cap extensions and minutes per app per day, disable Ignore for today, or require a phrase. Progressive delays run for 5, 15, 30, 60 and then 120 seconds. A minute cap disables all-day overrides. A temporary override applies to one app, including when its shared budget is exhausted. It does not extend time for other group members. Time used still counts toward budgets.
- **Manage limits** in bulk, pause all until reset, or delete all after confirmation. Choose a custom expiry message, daily percentages and warnings at 1, 5, 10 or 15 minutes. Android notifications are optional. Android 13 and later ask for notification permission when you switch them on. Brief on-screen warnings remain the default.

## Local reports

**Screen time** and **Ignore history** are independent. They start when enabled and do not import earlier activity. Each dashboard shows today, the current week or the current month. Tracking uses the existing timer service. Screen time estimates foreground use for launcher apps outside the exemption list. Unlock counts use Android user-present events. App switches and overlays may affect these estimates.

Ignore history shows recorded time for timed apps, extensions granted, minutes actually used during timed extensions and confirmed ignores. An all-day override counts as one Ignore. A reached limit is counted once per app per day. Daily aggregates are stored locally. When recording, Still prunes data older than 31 days. Turning tracking off stops collection. You can clear each report independently. Daily counters needed to enforce a cap are separate from the reports.

## Changes in 0.2.0

- The launcher loads installed apps in the background and reuses its list on return to Home. Package changes refresh it automatically. Settings → Apps → Refresh apps provides a manual fallback.
- The drawer reuses rows while you scroll. Search prioritises exact names, then prefixes, then other matches. It recognises original names, aliases and accented Latin characters. Clear removes the search text. Back clears a query before closing the drawer.
- Settings → Gestures adds three levels of swipe sensitivity and optional haptics. Diagonal drags no longer trigger directional shortcuts. Double taps start on empty space. Swipe down to close the drawer from the top of the list.
- Home keeps the name-only tap targets from 0.1.1 and uses smaller timer labels. Battery updates leave the rest of the screen in place.
- Timers save progress on app switches and screen-off events. During continuous use, they check every 15 seconds or earlier for a warning or expiry. An abrupt process kill can lose the time since the last checkpoint. Time before the daily reset does not count toward the next day.

## Changes in 0.1.1

Home favourites respond to taps and long presses only across the width of the app name. The space beside a name is available for home gestures, including long-press for Settings. Timer text is separate. The app drawer keeps its full-width rows.

## Start here

1. Install the signed APK on a test phone. Open Still from your existing launcher and choose **Try it first**. Swipe up to browse installed apps.
2. Hold an app name for options. Add a few favourites, rename apps, or hide them. Search finds original names and aliases. Use Settings → Hidden apps to show hidden entries again.
3. Hold empty space for Settings. Choose **Home screen → Mode** for Essential, Blank or Custom. Blank keeps swipe up and long-press available. Choose Custom to return to your visibility preferences. Essential restores clock, date and favourites.
4. In Settings, choose **Set as default launcher** to make the system Home action open Still. To change back, open Android Settings → Apps → Default apps → Home app and select your previous launcher. The path varies by device.

## Timers and privacy

Choose Settings → App timers. For live limits, set Still as Home and enable **Still app timers** under Android Accessibility after reviewing the in-app explanation. This is optional. If the phone does not allow this access, leave it disabled. Without it, Still cannot track active use or interrupt other apps.

The service observes package names in window-change events. It counts elapsed time for timed packages while the display is interactive and unlocked. It does not request access to the view hierarchy. It keeps daily totals and settings in local app preferences. Android backup is disabled. Deleting an individual timer removes its limits and counters. Shared limits and separately saved reports remain until you remove them. Reset Still clears all preferences. Disable the service in Android Accessibility to stop monitoring entirely.

At expiry, Still requests the Android Home action. It cannot terminate another app, stop background sound, or guarantee a block. **Ignore** grants extra active minutes or pauses enforcement until the next daily reset. **Manage timer** lets you edit, pause or delete a limit. Editing the base daily limit keeps used time and clears temporary extensions.

This is a personal reminder. Recents, links, split screen, system overlays, vendor power management and screen locking can affect timing or show an app briefly. The service can be disabled at any time. Some phones restrict accessibility access for sideloaded apps. Primary dialler, system Settings and Home are excluded from the timer picker. App hiding is cosmetic. The drawer uses one launcher entry per package for the current user.

## Build

Open this folder in Android Studio with JDK 17 and Android SDK 34. Use Gradle 8.10.2 via the included wrapper. The first normal Gradle build needs access to its repositories.

Windows PowerShell

```powershell
.\gradlew.bat :app:assembleDebug
javac -encoding UTF-8 -d build/checks app/src/main/java/in/stillhome/launcher/Budget.java app/src/main/java/in/stillhome/launcher/LauncherRules.java app/src/main/java/in/stillhome/launcher/Policy.java checks/BudgetCheck.java checks/LauncherCheck.java checks/PolicyCheck.java
java -cp build/checks in.stillhome.launcher.BudgetCheck
java -cp build/checks in.stillhome.launcher.LauncherCheck
java -cp build/checks in.stillhome.launcher.PolicyCheck
javac -encoding UTF-8 -d build/checks checks/stubs/android/content/SharedPreferences.java app/src/main/java/in/stillhome/launcher/ProfileStore.java app/src/main/java/in/stillhome/launcher/ConfigFile.java app/src/main/java/in/stillhome/launcher/Scene.java app/src/main/java/in/stillhome/launcher/Softener.java app/src/main/java/in/stillhome/launcher/Vault.java checks/ProfileCheck.java checks/StableCheck.java
java -cp build/checks in.stillhome.launcher.ProfileCheck
java -cp build/checks in.stillhome.launcher.StableCheck
```

The debug APK appears under app/build/outputs/apk/debug. A local debug build has a different signing identity from the provided preview. Switching between them requires uninstalling the old build, which erases preferences. Keep the previous launcher installed.

With Python 3 and JDK 17 on your PATH, run `python checks/test_status_bars.py` to check status bar behaviour with simulated Android window and inset objects.

## Phone test checklist

- On 1.0.0, show the status bar and switch between bright and dark wallpapers. Verify the image reaches the top edge, the icons remain readable and interactive text clears the camera cutout. Rotate the phone, hide the bar, then open the drawer and Settings to check their regular backgrounds.

- Install over 0.9 and check the existing profile and active timers. Reboot and verify timer access, expiry, reset and profile switching.
- Check wallpaper framing in both orientations, including very wide photos, locked positioning and foreground tracing. Switch to a second profile and verify that its wallpaper stays independent.
- Try TalkBack, a large display font, handedness, lock and notification gestures, then revoke access. Verify PIN fallback, cancellation and re-locking after leaving Still.
- Confirm single-result launch cancels when search is cleared. Test strict focus, holding Ignore and emergency access.
- Import a 0.9 backup and restore a password-protected backup. Verify that an incorrect password leaves settings intact.
- Compare idle battery use, scrolling, startup time and memory with and without tilt effects. Test battery saver.

- Duplicate Everyday, change a favourite and a timer, then switch back. Verify separate counters, overlapping schedules and temporary focus expiry.
- Try the smallest date size, a stacked clock and an imported font in both orientations. Verify the preview against Home.
- Test lock, pause, resume, track changes and revoking music access. Check that Blank mode hides all controls.
- Restore a backup with profiles and a custom font. Try a truncated copy and verify the current configuration survives.
- Update from the signed 0.3.0 APK with existing timers. Check that favourites, aliases and remaining time are retained.
- Create a shared limit on two apps. Exhaust it across both, then Ignore on only one app. Verify the other remains restricted.
- Try an overnight block, a session with cooldown, a daily open cap and a Monday weekly reset.
- Enable each dashboard independently. Check that disabling collection stops new totals and that clearing a report does not reset caps.
- Check the optional warning both with and without Android notification permission.

- Check the default Home action, Back, screen rotation and lock/unlock.
- Test low, normal and high swipe sensitivity. Check diagonal drags and verify the drawer scrolls back to the top before it dismisses.
- Try search by exact alias, original name and prefix. Open an app's options, go back and check the query and scroll position. Install or remove an app and check the drawer.
- Hide everything in Blank mode. Verify long press → Settings and swipe up → All apps.
- Check a short favourite at left, centre and right alignment. Tap the name, then the space beside it. Only the name should open the app. Hold the name for app options and hold empty space for Settings.
- Repeat with letter spacing, a long name that wraps and a timer indicator. Tap the short line's empty area and the timer. Neither should launch the app.
- Rename an app. Search both names, hide it, check that both disappear, then unhide.
- Set a one-minute limit for a nonessential app. Switch away midway, then return. Confirm the time away does not count.
- Confirm expiry returns to Still. Try reopening from the drawer, Recents and a notification. Check the screen shown for each route.
- Try Ignore, verify that the extension expires, then delete the expired timer and reopen the app.
- Turn the service off and check the access status. Switch back to the previous home app.

The JVM tests cover budgets, timer scheduling, search, gesture decisions, profiles and backup validation. They do not simulate Android window events or real touch dispatch.