# Runner Metronome

An Android metronome for running: 120 to 150 BPM in steps of 5. Clicks play over music or podcasts and continue with the screen locked. Playback stops if headphones disconnect.

## Start with Mi Fitness

Turn on "Start with Mi Fitness workouts" and allow notification access when Android asks. The metronome starts when Mi Fitness shows its "Working out…" notification and stops when that notification goes away. If you started the metronome yourself, it keeps running after the workout.

Other fitness apps can be added to `SIGNALS` in `WorkoutListener.kt` by package name and notification channel.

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
