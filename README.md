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
- Open Progress photos from the Progress tab to capture, browse, and delete check-ins after confirmation.
- Use an in-app CameraX preview, switch front/back cameras, and save a photo with an optional caption.
- Delete a completed workout and its logged sets from History after confirmation.
- Store routines, workouts, and sets locally with Room.
- View duration, set count, and lifting volume in each workout. Volume is calculated as the sum of weight multiplied by reps.
- Choose System, Light, or Dark appearance.
- Choose a 60-, 90-, or 120-second rest duration.
- Run a 30-, 45-, or 60-second timed set after a five-second preparation countdown.
- Enable optional accelerometer and proximity controls for timers.
- Configure a daily training reminder in Settings and run an on-demand WorkManager check with a visible result.

## Screens and navigation

| Screen | Main actions |
| --- | --- |
| Workout tab | Start or resume a workout and manage routines |
| Progress | See recent volume, best weights, and progress photos |
| Routine editor | Create, update, or delete a routine |
| Active workout | Choose exercises, review previous sets, log and edit sets, use timers, or finish the session |
| History | Browse completed workouts, open their details, or delete them after confirmation |
| Settings | Change appearance, rest duration, hands-free controls, and training reminders |
| Progress photos | Browse saved check-ins, open the camera, and delete photos |
| Photo check-in | Grant camera access, preview, switch cameras, capture and save |

Navigation Compose defines these destinations in MainActivity.kt. Completed workout details use the Workout screen with its saved set list.

## Design evidence and clickable prototype

Open the [public Penpot prototype](https://design.penpot.app/?screen=viewer&file-id=d8b5dc91-8a10-80c6-8009-19dd2f2c8c83&page-id=d8b5dc91-8a10-80c6-8009-19dd2f2c8c84&section=interactions&frame-id=a7c7d4b1-772e-809e-8009-19dd721d14dd&index=0&share-id=966c1646-ae60-4acd-acf1-309747ed2cdd). It uses fixed sample data to show the exercise picker, set table, finish confirmation and Progress screen. The report also includes the earlier sitemap, wireframes, landscape and dark theme studies.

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

1. In Workout, start an empty workout or choose a saved routine.
2. Tap Add exercise to select a movement from the library or enter a custom name.
3. Enter weight and reps, then tap the checkmark. The set appears in that exercise's table and rest starts automatically.
4. Tap Finish and Save workout to open History. The next session shows the previous set for that exercise.
5. Open Progress to see recent training volume, best weights and progress photos.

## Hands-free timers

Enable Hands-free timers in Settings before opening an active workout.

### Accelerometer

Stillness detection compares acceleration direction as well as magnitude, preventing a rotating phone with constant gravity magnitude from being treated as stationary. SensorGesturesTest has six passing local tests covering the stationary hold, rotation, movement/reset, invalid samples, proximity gesture sequencing, and short/long/interrupted covers. These tests verify the gesture rules; the emulator checks recorded below verify actual sensor callbacks and manual fallback.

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
| app/schemas/ | Exported Room schemas and migration history |
| app/src/androidTest/ | Device-based database and application-context tests |
| app/src/test/ | Local test directory |
| gradle/libs.versions.toml | Dependency version catalogue |
| gradle/wrapper/ | Gradle wrapper configuration and JAR |

WorkoutSet references its parent Workout through a Room foreign key with cascading deletion. Routine exercises are currently stored as newline-separated text. Room queries provide Flows which the ViewModel exposes as StateFlows, and the UI collects them with lifecycle awareness.

Schema version 2 adds ProgressPhoto metadata and a migration from version 1 that preserves existing routines, workouts, and sets. This supports the progress-photo gallery, accessible from Today. PhotoMigrationTest exercises the upgrade from the exported version 1 schema and photo record insertion and deletion. It passed on the separate Android 15 verification emulator on 2 December 2026.

PhotoStorage handles temporary captures, copies saved images into app-private files, stores their metadata in Room, and removes files when records are deleted. Its startup orphan cleanup preserves referenced images and gives interrupted captures a 24-hour grace period. PhotoStorageTest checks the file/record lifecycle, orphan handling, and rollback after a failed Room insert. It passed on the verification emulator. Gallery images are decoded off the main thread at a bounded size, and their EXIF orientation is applied before display. Missing files display a fallback message.

## Photo check-ins

Open Today, Progress photos, then Take progress photo. Allow camera access, enter an optional caption, choose the front or back camera, and use Capture and save. Successful capture returns to the gallery. The camera binds its preview and image-capture use cases to the screen lifecycle and unbinds them on disposal. Permission is checked again after returning from app settings. An unavailable camera or capture failure shows a retry message.

The implementation uses CameraX 1.7.0. Captured JPEGs are stored in app-private storage and need only camera permission. Capture, gallery display after activity recreation, cancellation of deletion, confirmed deletion, and removal of the file and database record passed the PhotoCheckInTest on the verification emulator. Permission denial, rotation while capturing, and physical-device behavior still need verification.

Camera implementation references are the official [CameraX architecture guide](https://developer.android.com/media/camera/camerax/architecture) and [CameraX release notes](https://developer.android.com/jetpack/androidx/releases/camera).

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

On 2 December 2026, the photo-enabled debug APK, instrumentation APK, and local tests built successfully. Direct AndroidJUnitRunner execution on a separate fresh Android 15 verification AVD passed GymDatabaseTest, PhotoMigrationTest, PhotoStorageTest, and PhotoCheckInTest. The camera test covers real CameraX capture, gallery return, activity recreation, cancellation of deletion, and confirmed deletion, with a 90-second timeout. The original AVD remains preserved after its filesystem-corruption boot failure. Gradle's connected-test worker failed in this environment, so direct ADB instrumentation was used for these results.

Two regression-test issues were corrected during verification. The migration test now accepts schema entities with no indices array. The camera test waits for the gallery before checking the saved record, preventing the caption's text field from satisfying its save-completion check.

Reports are generated under app/build/reports/, including tests/testDebugUnitTest/ and androidTests/connected/debug/.

## Remaining assignment work

- Verify CameraX preview, capture, permission handling, and saved-photo display on a working emulator or physical device.
- Verify reminder scheduling, notification permission, cancellation, and visible WorkManager results on a device.
- Broader validation, timer, sensor, and Compose UI tests.
- Portrait and landscape checks across every screen, plus light and dark screenshots.
- Information architecture, wireframes, and a publicly accessible clickable prototype.
- The final report and combined demonstration/code-review recording.

## Reminder development

The TrainingReminderWorker backend is being added with WorkManager 2.12.0. It checks the chosen local time, suppresses duplicate reminders on the same local date, skips days with a completed workout, and checks notification permission and channel availability. Its result is saved for display in Settings. ReminderPolicyTest checks time boundaries and daily suppression; both tests passed alongside the debug build on 2 December 2026.

ReminderScheduler manages a unique 15-minute periodic check and an on-demand check, requiring the battery to be above its low threshold. Enabling or changing the time replaces the periodic request. Disabling cancels both requests and dismisses the notification. App startup reconciles the saved setting while preserving an existing schedule. Reminder checks use local data and require no network connection. Delivery is approximate because WorkManager can defer background work.

In Settings, enable Daily training reminder and grant notification permission when prompted. Use Change reminder time to select a 24-hour time, or Cancel to keep the current value. Check reminder now schedules a real one-time worker; its saved result and completion time appear in the card. Checks before the chosen time or after today's reminder return a no-reminder-due result. Notification denial and a disabled channel produce visible outcomes. Use Enable notifications to grant permission or open system settings. Device verification of the reminder worker and Settings interactions passed as recorded below.

ReminderSchedulerTest passed on the separate Android 15 verification emulator on 2 December 2026. It verifies the battery constraint, preservation of a schedule during startup reconciliation, replacement after a time change, cancellation when disabled, a real successful one-time worker and its output, and a visible persisted result. The test restores the previous reminder preferences. Notification delivery and Settings interaction still need their own device checks.

ReminderNotificationTest covers runtime notification permission denial, delivery, daily suppression, and completed-workout suppression. Its earlier AppOp-based simulation failed the blocked-notification assertion on API 35. Revised tests run actual permission denial first, with permission revoked before instrumentation starts, then grant permission for delivery checks. Both cases passed on the separate Android 15 verification emulator on 3 December 2026. Raw AndroidJUnitRunner output confirmed success for both methods without assumption skips. Reminder preferences are restored afterward; notification permission remains granted on the test device after the delivery case.

Startup reconciliation also cancels a leftover on-demand check and dismisses a reminder notification when the saved setting is off. This covers an interruption between saving the off setting and completing cancellation. The expanded ReminderSchedulerTest passed on the verification emulator on 3 December 2026, including cancellation of a delayed check after recovering an off setting. Settings interaction and orientation checks subsequently passed as recorded below.

SettingsInteractionTest passed on the separate Android 15 verification emulator on 3 December 2026. It verifies Light/Dark/System selection, rest duration, hands-free preferences, reminder time Save/Cancel, landscape state retention, and the result of a real on-demand worker displayed in Settings. The hands-free switch also has an explicit accessibility label.

The result-display assertion uses the card's unmerged semantics. Earlier emulator startup runs timed out while loading DEX under heavy scheduling pressure. The passing run used four virtual CPU cores and precompiled app/test DEX before instrumentation. Raw runner output recorded one successful test. The subsequent 28-screenshot review and its coverage limits are recorded below.

WorkManager references are the official [release notes](https://developer.android.com/jetpack/androidx/releases/work) and [work-request guide](https://developer.android.com/develop/background-work/background-tasks/persistent/getting-started/define-work).

## Repository workflow

Keep each development step small and give it a commit message describing the completed change. Check the affected behavior before committing, and update this README when setup or features change.

Source, resources, Gradle build files, the wrapper, Room schema, and tests are included in Git. Generated build output, Gradle caches, and the local SDK path are ignored.

Process-restart persistence was checked on the separate Android 15 emulator on 3 December 2026: a routine and exercise created through the UI remained visible after force-stopping the package, confirming its process had ended, and cold-starting a new process. The test-owned routine was then deleted through the confirmation UI. This check covers routines; it does not claim a restart check for every data type.

Camera permission denial was checked through the Android 15 system prompt on 3 December 2026. After choosing Don't allow, the app kept its explanation, Allow camera button and app-settings recovery link visible, including after landscape rotation. Granted-camera landscape controls were also reached by scrolling. That check exposed the native preview drawing over the caption; the preview now clips to its view outline. A follow-up screenshot showed the caption unobscured, and PhotoCheckInTest passed again with actual capture, recreation and confirmed deletion.

On 3 December 2026, injected Android emulator accelerometer events triggered the real workout countdown/timed set, and a far-near-far proximity gesture ended rest. Sensor registration history showed accelerometer unregistration after backgrounding and registration on resume. The original sensor values and hands-free setting were restored. On 9 December 2026, the verification emulator was cold-started with its accelerometer and proximity hardware disabled. Android reported neither sensor; both unavailable-sensor instructions appeared, and manual timed-set start/cancel and rest start/end passed. The emulator was shut down and its original configuration restored, with matching SHA-256 hashes. No app data or preferences were changed.

Selecting Dark while Android stayed in Light mode exposed low-contrast status icons. System bar icon appearance now follows the app's chosen theme. Dark and Light Settings screenshots on the Android 15 emulator confirmed readable icons after switching; the original System preference was restored. The wider screen/orientation visual review is recorded below.

A 28-screenshot review on 3 December 2026 covered Today, Routines, the routine editor, History, Settings, progress photos and the active workout in Light/Dark and portrait/landscape. Screens remained readable, with scrolling reaching the editor and set-entry controls in landscape. The run used empty routine/history lists, an existing photo and an active workout; it does not claim exhaustive coverage of every populated detail or dialog state.
