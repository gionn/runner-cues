# Runner Cues

An Android app with two independent tools for running. Use either one alone or both together, including with the screen locked.

- Metronome: clicks from 120 to 200 BPM in steps of 5, played over music or podcasts. It stops if headphones disconnect.
- Heart rate: spoken warnings when you go over a maximum, or under an optional minimum. It needs a band or watch that broadcasts its heart rate over Bluetooth in Xiaomi's format.

<p>
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1_metronome.png" width="250" alt="Metronome tab set to 165 BPM, with tempo buttons, Start and click volume">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3_metronome_settings.png" width="250" alt="Metronome settings, with a switch to start with Mi Fitness workouts">
</p>
<p>
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2_heart_rate.png" width="250" alt="Heart rate tab before starting, with a heart behind the reading, Start, a maximum of 160 and a minimum of 120">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4_heart_rate_settings.png" width="250" alt="Heart rate settings, with switches for the minimum heart rate and starting with Mi Fitness workouts, and buttons to change or forget the band">
</p>

## Why

I run with a cheap Xiaomi Smart Band and the Mi Fitness app. Mi Fitness has a metronome, but it takes a lot of taps to set up, and its ticks lag when I'm also listening to music. I don't expect either to be fixed, since the metronome is a side feature of a much bigger app.

Heart rate warnings are missing entirely. High-end watches such as Garmin's have them, but I'm not going to buy a new device just for a software feature. So I ended up shipping this app in a couple of hours, before my next run.

## Heart rate

On Android 12 or newer, the app can read the heart rate that a band or watch broadcasts over Bluetooth in Xiaomi's format. Turn on heart rate sharing for it in its companion app, such as Mi Fitness, open the Heart rate tab, tap Start and pick your band. Set the maximum with the buttons under Start. To add a minimum or change the band, tap Settings.

While monitoring runs, the app says:

- "Slow down" after 10 seconds over the maximum, then every 30 seconds while you stay over
- "Speed up" after 10 seconds under the minimum, then every 30 seconds while you stay under
- "OK" after 10 seconds back in range
- "Heart rate stuck for more than 60 seconds" when the band keeps sending the same number, then every 30 seconds with the new duration
- "Heart rate signal lost" after 30 seconds without a reading, then every 30 seconds
- "Heart rate back" when the number changes again after either warning

The band keeps broadcasting its last value when it stops measuring, for example with a loose strap. The app therefore shows "--" until the value changes, and stops trusting a number that stays the same for 60 seconds.

If the app says the heart rate is stuck or lost while the band is on tight, the log shows why. Each monitoring session writes its own file, and the app keeps the last five. To copy them to a computer:

```sh
adb pull /sdcard/Android/data/net.gionn.runnercues/files/heart-rate-logs
```

In the log, "last broadcast" is when the phone last heard the band, "last reading" is when a broadcast last had a usable heart rate, and "last change" is when the number last changed. A recent broadcast and reading with an old change means the band kept sending the same number.

Wrist readings can lag or be wrong. This is a pacing aid, not a medical device.

## Optional: start with Mi Fitness workouts

Both tools work without this, and it is off by default. If you record workouts in Mi Fitness, the tools can start and stop with them. Each tool has its own "Start with Mi Fitness workouts" switch, under Settings on its tab. Allow notification access when Android asks. The tool starts when Mi Fitness shows its "Working out…" notification and stops when that notification goes away. Anything you started yourself keeps running after the workout.

Other fitness apps can be added to `SIGNALS` in `WorkoutListener.kt` by package name and notification channel.

## Privacy

The app has no internet permission, so it cannot send data anywhere. It has no ads or analytics.

- Bluetooth scanning is used only to find your band and read its heart rate. The app stores the address of the band you pick, and does not record heart rates.
- The app keeps logs of the last five heart rate sessions on the phone. They hold times and Bluetooth problems, not heart rates.
- Notification access is optional and used only to detect Mi Fitness workouts. The app does not store notifications.

## Build

You need JDK 21 and the Android SDK with platform 37.0. Set `JAVA_HOME` to the JDK and `ANDROID_HOME` to the SDK, then run:

```sh
./gradlew test lint assembleDebug
```

## Install

Enable USB debugging on the phone (Android 8 or newer), connect it, then run:

```sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

You can also copy the APK to the phone and open it there.

## Release

Pushing a version tag builds the APK, signs it and publishes a GitHub release with the APK and its SHA-256 checksum. Published files and tags cannot be changed, so a mistake needs a new version.

1. In `app/build.gradle.kts`, raise `versionCode` by one and set `versionName` to the new [semantic version](https://semver.org), such as `1.1.0`. Pre-release versions such as `1.1.0-rc.1` are not supported.
2. Optionally describe the release in `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt`. The commit list is added for you.
3. Merge the change to `master` through a pull request. It can be part of the last feature pull request.
4. Tag the merged commit with the same version and push only the tag: `git switch master && git pull && git tag v1.1.0 && git push origin v1.1.0`.

The repository needs immutable releases enabled, and the secrets `KEYSTORE_BASE64` (the signing keystore, base64 encoded) and `KEYSTORE_PASSWORD`. Keep a backup of the keystore: without it, new versions cannot update an installed app.

## License

Copyright (C) 2026 Giovanni Toraldo

This program is free software: you can redistribute it and/or modify it under the terms of the GNU General Public License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later version. See [LICENSE](LICENSE).

This project is not affiliated with Xiaomi. Mi Fitness and Xiaomi Smart Band are names of Xiaomi products.
