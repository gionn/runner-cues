# AGENTS.md

This file provides guidance to AI coding agents (Claude Code, Codex, Copilot) when working with code in this repository.

An Android app (Kotlin, Compose, one `app` module) with two independent tools for running: a metronome and a heart rate monitor. `README.md` describes what the user sees and hears.

## Commands

Gradle needs a full JDK 21. If it reports "No Java compiler found", `java` on the `PATH` is only a runtime: set `JAVA_HOME` to a JDK. `ANDROID_HOME` must point to an SDK with platform 37.0.

```sh
./gradlew test lint assembleDebug                                # full check
./gradlew testDebugUnitTest --tests '*HeartRateCoachTest'        # one class
./gradlew testDebugUnitTest --tests '*HeartRateCoachTest.being*' # one test, by the start of its name
adb install -r app/build/outputs/apk/debug/app-debug.apk         # stops any running session on the phone
```

## Architecture

`RunService` is the one foreground service. It holds the set of active `Feature`s (`METRONOME`, `HEART_RATE`), which start and stop separately, and stops itself when the set is empty. Its companion exposes `active` and `heartRate` as Compose state, which the screens read directly. There is no binding, view model or DI.

`Settings` wraps SharedPreferences. Screens write to it and the running service picks up changes, so limits, tempo and volume apply mid-session without a service command.

- Metronome: `ClickPlayer` streams to `AudioTrack` on its own thread, and `ClickGenerator` places clicks by sample count with an integer phase. Do not use timers for beats. The app never requests audio focus, because that could pause the user's music.
- Heart rate: `BandScanner` (Bluetooth) feeds `HeartRateMonitor` (one-second tick and speech), which asks `HeartRateCoach` what to say. The coach is plain Kotlin with the clock passed in, so timing rules belong there. `cueFor` is the only definition of above, below and in range, shared by the voice and the screen.
- Autostart: `WorkoutListener` watches for the Mi Fitness workout notification and starts the features set to follow workouts. When the workout ends, only features it started are stopped.
- UI: both tabs share `DialScreen`, so a layout change there affects both.

## Device behavior found by testing

These come from a Xiaomi Smart Band 7 and an Android 15 phone. The code depends on them and unit tests cannot check them.

- The band sends its heart rate in manufacturer data `0x0157`, byte 3, without a connection. It keeps repeating the last value when it is not worn or not measuring, and nothing marks that value as old. Only a changing value counts as live.
- Mi Fitness posts an ongoing notification on channel `com.xiaomi.wearable-location` for the length of a workout, including pauses.
- Android 15 classifies notifications for listeners as conversations, alerting or silent, never "ongoing". A listener filter set to `ongoing` receives nothing. Android keeps the first filter it stored across app updates, so testing a filter change needs an uninstall.

## Constraints

- Compose BOM is held at 2026.09.00. Newer releases need compile SDK 37.1 or later, and the project compiles against 37.0.
- Heart rate needs Android 12. Below that the tab bar is hidden and only the metronome shows (`minSdk` is 26).

## Releasing

Follow "Release" in `README.md`.

- `master` only accepts squash-merged pull requests with a passing `build` check, so never push to it directly.
- Before merging the last pull request meant for a release, offer to include the version bump and changelog in it. This avoids a separate release pull request.
- Tag the squashed commit on `master`, not the branch commit, and push only the tag. That publishes a release that cannot be changed, so ask first.

## Tests

Tests run on the JVM with Robolectric. Robolectric records service starts without running them, so use `RunServiceDriver` to deliver them. `ShadowAudioTrack` only records `ByteBuffer` and byte array writes, not `short[]`. Simulated heart rates must vary between readings, or the coach treats them as old.
