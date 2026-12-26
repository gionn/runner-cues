# Runner Cues

An Android app with two independent tools for running. Use either one alone or both together, including with the screen locked.

- Metronome: clicks from 120 to 150 BPM in steps of 5, played over music or podcasts. It stops if headphones disconnect.
- Heart rate: spoken warnings when you go over a maximum, or under an optional minimum.

## Heart rate

On Android 12 or newer, the app can read the heart rate that a Xiaomi Smart Band 7 broadcasts over Bluetooth. Turn on heart rate sharing for the band in Mi Fitness, open the Heart rate tab, tap Start and pick your band. Set the maximum with the buttons under Start. To add a minimum or change the band, tap Settings.

While monitoring runs, the app says:

- "Slow down" after 10 seconds over the maximum, then every 30 seconds while you stay over
- "Speed up" after 10 seconds under the minimum, then every 30 seconds while you stay under
- "OK" after 10 seconds back in range
- "Heart rate lost" after 30 seconds without a new value, then every 30 seconds until values change again

The band keeps broadcasting its last value when it stops measuring, for example with a loose strap. The app therefore shows "--" until the value changes, and treats 30 seconds on the same number as lost.

Wrist readings can lag or be wrong. This is a pacing aid, not a medical device.

## Start with Mi Fitness

Each tool has its own "Start with Mi Fitness workouts" switch: on the Metronome tab, and in Settings on the Heart rate tab. Allow notification access when Android asks. The tool starts when Mi Fitness shows its "Working out…" notification and stops when that notification goes away. Anything you started yourself keeps running after the workout.

Other fitness apps can be added to `SIGNALS` in `WorkoutListener.kt` by package name and notification channel.

## Privacy

The app has no internet permission, so it cannot send data anywhere. It has no ads or analytics.

- Bluetooth scanning is used only to find your band and read its heart rate. The app stores the address of the band you pick, and does not record heart rates.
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
3. Commit, then tag with the same version and push: `git tag v1.1.0 && git push origin master v1.1.0`.

The repository needs immutable releases enabled, and the secrets `KEYSTORE_BASE64` (the signing keystore, base64 encoded) and `KEYSTORE_PASSWORD`. Keep a backup of the keystore: without it, new versions cannot update an installed app.

## License

Copyright (C) 2026 Giovanni Toraldo

This program is free software: you can redistribute it and/or modify it under the terms of the GNU General Public License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later version. See [LICENSE](LICENSE).

This project is not affiliated with Xiaomi. Mi Fitness and Xiaomi Smart Band are names of Xiaomi products.
