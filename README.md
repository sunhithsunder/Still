# Still 0.2.0

Still is a text-only Android home launcher. It uses platform views and Java, runs on Android 8.0 or newer, and requests no internet permission. The launcher, app drawer and settings work without timer access.

[Download the latest APK from Releases](https://github.com/sunhithsunder/Still/releases/latest). Install over the previous signed version to keep your settings.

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

The service observes package names in window-change events. It counts elapsed time for timed packages while the display is interactive and unlocked. It does not request access to the view hierarchy. It keeps daily totals and settings in local app preferences. Android backup is disabled. Delete a timer to clear that app’s limit, usage and extra time. Reset Still clears all preferences. Disable the service in Android Accessibility to stop monitoring entirely.

At expiry, Still requests the Android Home action. It cannot terminate another app, stop background sound, or guarantee a block. **Ignore** grants extra active minutes or pauses enforcement until the next daily reset. **Manage timer** lets you edit, pause or delete a limit. Editing keeps used time and clears temporary extensions.

This is a personal reminder. Recents, links, split screen, system overlays, vendor power management and screen locking can affect timing or show an app briefly. The service can be disabled at any time. Some phones restrict accessibility access for sideloaded apps. Primary dialler, system Settings and Home are excluded from the timer picker. App hiding is cosmetic. The drawer uses one launcher entry per package for the current user.

## Build

Open this folder in Android Studio with JDK 17 and Android SDK 34. Use Gradle 8.10.2 via the included wrapper. The first normal Gradle build needs access to its repositories.

Windows PowerShell

```powershell
.\gradlew.bat :app:assembleDebug
javac -encoding UTF-8 -d build/checks app/src/main/java/in/stillhome/launcher/Budget.java app/src/main/java/in/stillhome/launcher/LauncherRules.java checks/BudgetCheck.java checks/LauncherCheck.java
java -cp build/checks in.stillhome.launcher.BudgetCheck
java -cp build/checks in.stillhome.launcher.LauncherCheck
```

The debug APK appears under app/build/outputs/apk/debug. A local debug build has a different signing identity from the provided preview. Switching between them requires uninstalling the old build, which erases preferences. Keep the previous launcher installed.

## Phone test checklist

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

The JVM tests cover budgets, timer scheduling, search and gesture decisions. They do not simulate Android window events or real touch dispatch.

## Scope of this release

Includes appearance, visibility, favourites, app management, gestures, individual daily timers, warnings, Ignore, reset hour and launcher selection. Future work includes shared limits, weekday schedules, focus profiles, music controls and settings export.
