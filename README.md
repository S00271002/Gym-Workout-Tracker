# Gym Workout Tracker

An Android strength-training app for creating routines, logging sets, and reviewing completed workouts. This project is being developed for the Mobile Applications assignment.

## Current features

- Create, view, edit, and delete routines with an exercise list.
- Start a quick workout or start from a saved routine.
- Resume the existing active workout when starting another session.
- Log an exercise, weight in kilograms, and a positive whole-number rep count.
- Edit and delete sets during an active workout.
- Finish a workout and view its sets in History.
- Rename a completed workout from its details screen, with Save and Cancel controls.
- Delete a completed workout and its logged sets from History after confirmation.
- Store routines, workouts, and sets locally with Room.
- View total sets, reps, and lifting volume in each workout. Volume is calculated as the sum of weight multiplied by reps.
- Choose System, Light, or Dark appearance.
- Choose a 60-, 90-, or 120-second rest duration.
- Run a 30-, 45-, or 60-second timed set after a five-second preparation countdown.
- Enable optional accelerometer and proximity controls for timers.

## Screens and navigation

| Screen | Main actions |
| --- | --- |
| Today | Start or resume a workout, view totals, start a routine |
| Routines | Browse routines and open the routine editor |
| Routine editor | Create, update, or delete a routine |
| Workout | Review totals, log, edit, and delete sets, use timers, finish the session |
| History | Browse completed workouts, open their details, or delete them after confirmation |
| Settings | Change appearance, rest duration, and hands-free controls |

Navigation Compose defines these destinations in MainActivity.kt. Completed workout details use the Workout screen with its saved set list.

## Build and run

The project currently uses Android Gradle Plugin 9.4.1, Gradle 9.9.0, Kotlin Compose plugin 2.2.10, and a Java 25 Gradle daemon toolchain. Java source compatibility is configured as Java 11. Android minimum SDK is API 26, with compile and target SDK set to API 37.

1. Clone the repository.

   ```powershell
   git clone https://github.com/S00271002/Gym-Workout-Tracker.git
   cd Gym-Workout-Tracker
   ```

2. Open the repository root in an Android Studio version that supports the configured Android Gradle Plugin.
3. Install Android SDK Platform 37 through SDK Manager, accept the SDK licences, and let Gradle sync. The first sync needs internet access to download dependencies and, if needed, the configured Java toolchain.
4. Configure the local SDK location through Android Studio. It creates the machine-specific local.properties file.
5. Select an emulator or physical Android device running API 26 or higher, then run the app configuration.

The local development emulator used so far is Android 15 / API 35. A device with an accelerometer and proximity sensor is needed to exercise both hands-free features.

To build a debug APK from PowerShell at the repository root, run the checked-in wrapper.

```powershell
.\gradlew.bat :app:assembleDebug
```

The APK is written to app/build/outputs/apk/debug/app-debug.apk.

With a device connected, install it using the following command.

```powershell
.\gradlew.bat :app:installDebug
```

On macOS or Linux, use ./gradlew in place of .\gradlew.bat.

## Try the main workout flow

1. Open Routines, choose Create routine, enter a name, and enter exercises one per line.
2. Save the routine and start it from Today.
3. Select or enter an exercise, enter a weight such as 60 and reps such as 8, then choose Log set.
4. The set appears below the timer. Logging keeps the weight and clears the reps for the next set.
5. Use Edit to correct a set, or Delete to remove it after confirmation.
6. Close and reopen the app, then use Resume workout to inspect the saved sets.
7. Finish the workout and open it from History.
   Choose Rename workout to give the completed session a more descriptive name. Blank names cannot be saved.
8. To remove a completed session, choose Delete workout in History. Cancel keeps it. Confirming Delete removes the workout and its sets.

Room stores data in the app's local gym.db database. Settings are saved in SharedPreferences. Clearing app storage or uninstalling the app can remove local data.

## Hands-free timers

Enable Hands-free timers in Settings before opening an active workout.

### Accelerometer

Choose Arm hands-free start and place the phone down. The app looks for approximately 1.5 seconds of stable acceleration near gravity, then begins a five-second preparation countdown followed by the chosen timed-set duration. Start timed set provides a manual control.

### Proximity sensor

Start a rest timer with the sensor uncovered. Cover it briefly, then uncover it to end rest. The current gesture accepts a cover duration between 150 milliseconds and two seconds. End rest provides a manual control.

Sensor listeners are registered while the Workout screen is resumed and the relevant timer phase is active. The app displays fallback instructions if a required sensor is unavailable.

Timer deadlines use elapsed realtime and the screen saves timer state for configuration changes. Behavior across process termination, device reboot, navigation away from the Workout screen, and extended background use still needs dedicated verification. Timers currently provide on-screen feedback.

## Code structure

The following Kotlin files are under app/src/main/java/com/example/gymworkouttracker/.

| File | Purpose |
| --- | --- |
| MainActivity.kt | Compose screens, forms, navigation, and confirmation dialogs |
| GymViewModel.kt | StateFlow state, data operations, validation, and settings |
| GymDatabase.kt | Room entities, DAO, and database singleton |
| WorkoutTimer.kt | Timer UI, deadlines, sensor handling, and lifecycle cleanup |
| ui/theme/ | Material 3 theme and typography |

Additional project directories include the following.

| Directory or file | Purpose |
| --- | --- |
| app/schemas/ | Exported Room schema for version 1 |
| app/src/androidTest/ | Device-based database and application-context tests |
| app/src/test/ | Local test directory |
| gradle/libs.versions.toml | Dependency version catalogue |
| gradle/wrapper/ | Gradle wrapper configuration and JAR |

WorkoutSet references its parent Workout through a Room foreign key with cascading deletion. Routine exercises are currently stored as newline-separated text. Room queries provide Flows which the ViewModel exposes as StateFlows, and the UI collects them with lifecycle awareness.

## Tests and verification

Run local tests with the following command.

```powershell
.\gradlew.bat :app:testDebugUnitTest
```

Run device tests with an emulator running or a physical device connected.

```powershell
.\gradlew.bat :app:connectedDebugAndroidTest
```

GymDatabaseTest.workoutCrudAndSingleActiveSession uses an in-memory Room database. It checks routine creation and updates, reuse of an active session, set creation and updates, completion followed by a new session, cascading set deletion, and routine deletion. The template local arithmetic test and device application-context test are also present.

On 29 November 2026, the debug build, local tests, and two device tests passed on the Android 15 development emulator. These results establish database behavior within that test run. UI flows, persistence after process termination, sensor gestures on hardware, and full orientation/theme coverage still need recorded verification.

Reports are generated under app/build/reports/, including tests/testDebugUnitTest/ and androidTests/connected/debug/.

## Remaining assignment work

- CameraX preview, capture, permissions, and saved photo display.
- A meaningful WorkManager background task and its observable result.
- Broader validation, timer, sensor, and Compose UI tests.
- Portrait and landscape checks across every screen, plus light and dark screenshots.
- Information architecture, wireframes, and a publicly accessible clickable prototype.
- The final report and combined demonstration/code-review recording.

## Repository workflow

Keep each development step small and give it a commit message describing the completed change. Check the affected behavior before committing, and update this README when setup or features change.

Source, resources, Gradle build files, the wrapper, Room schema, and tests are included in Git. Generated build output, Gradle caches, and the local SDK path are ignored.
