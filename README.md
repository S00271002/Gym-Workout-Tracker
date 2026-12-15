# Gym Workout Tracker

This is the Android app I made for my Mobile Applications assignment. I wanted somewhere to log sets and see what weight I used last time.

## What it does

Open **Workout** and start an empty workout or use a saved routine. Add an exercise, put in the weight and reps, and tap the tick. That saves the set and starts the rest timer. If you've logged that exercise before, you can see your previous set beside it.

Tap **Finish** and **Save workout** when you're done. You can reopen, rename or delete the workout from **History**. The **Progress** tab shows recent training volume, your best weights and your progress photos.

You can change the theme, rest time and training reminders in **Settings**. There are also optional hands-free controls. Put the phone down to start an armed timed set, or briefly cover and uncover the proximity sensor to end rest. There are buttons for both if you want to do it manually. Reminders use WorkManager, so the exact delivery time can vary.

## Give it a go

The [Penpot prototype](https://design.penpot.app/?screen=viewer&file-id=d8b5dc91-8a10-80c6-8009-19dd2f2c8c83&page-id=d8b5dc91-8a10-80c6-8009-19dd2f2c8c84&section=interactions&frame-id=a7c7d4b1-772e-809e-8009-19dd721d14dd&index=0&share-id=966c1646-ae60-4acd-acf1-309747ed2cdd) shows the picker, set table and Progress screen with sample data. To try the actual app:

1. Clone this repo and open the project in Android Studio.
2. Install Android SDK Platform 37 and let Gradle sync. The Gradle daemon uses Java 25.
3. Pick an emulator or phone with Android API 26 or higher, then press **Run**.

On Windows you can build it with `gradlew.bat :app:assembleDebug` and install it on a connected device with `gradlew.bat :app:installDebug`. On macOS or Linux use `./gradlew` in place of `gradlew.bat`. The debug APK is in `app/build/outputs/apk/debug/`.

## What's in the code

I used Kotlin and Compose for the screens and Room to save workouts and routines on the device. CameraX takes the progress photos, and WorkManager handles reminders.

- `MainActivity.kt` handles navigation and settings. The workout and progress screens are in `TrainingScreens.kt`.
- `GymViewModel.kt` handles UI state and saves changes through `GymDatabase.kt`.
- `WorkoutTimer.kt` handles the timed sets, rest and sensor gestures.

## What I checked

I built the app and ran the unit tests. On the Android 15 emulator I logged a bench press set, checked that rest started, saved the workout and opened it from History. The next session showed the previous set. The camera check also passed when I reran it through the Progress tab. I haven't checked the sensor gestures on a physical phone.

Run the unit tests with `gradlew.bat :app:testDebugUnitTest`. With an emulator or phone connected, run the device tests with `gradlew.bat :app:connectedDebugAndroidTest`. Revoke the app's notification permission on the test device before running the full device suite so it can test the denied case.
