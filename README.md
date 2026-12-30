# GazeMaze

GazeMaze is a ball-in-a-maze puzzle for Android that you steer with your eyes. The front
camera watches your irises, and looking left, right, up or down tilts the board so the ball
rolls that way. There is no backend: everything, including the face-tracking model, runs on
the device.

## How it works

```text
front camera -> CameraX frame -> MediaPipe Face Landmarker -> iris position inside the eye
             -> smoothing -> calibration -> board tilt -> ball physics -> Compose canvas
```

- **Eye tracking.** MediaPipe's face mesh returns 478 landmarks, including the centre of
  each iris. `GazeEstimator` measures where each iris sits between the corners of its eye,
  in units of eye width. That makes the reading independent of how far away the phone is
  and of head roll.
- **Calibration.** A phone screen covers only a few degrees of eye rotation, and every
  face is different. Before the first eye-steered game you look at five dots (the four
  screen edges, then the centre). This teaches the app your resting gaze, how far your eyes
  travel in each direction, and how wide your eyes stay open when you look down, which is
  how it tells a downward glance from a blink.
- **Steering.** Gaze acts like a joystick, not a pointer: looking away from the centre
  tilts the board, and the ball accelerates in that direction. A dead zone around the
  centre and a short low-pass filter keep landmark jitter from moving the ball. Blinks and
  brief tracking drop-outs hold the last tilt for 0.4 s, then level the board.
- **Touch fallback.** Dragging a finger on the board tilts it like a joystick and always
  overrides the eyes. This is how the game is played when there is no camera permission,
  no front camera, or no face in view, which includes the default emulator setup.
- **Privacy.** The app holds no network permission. MediaPipe ships a usage-statistics
  uploader that requests `INTERNET`; the manifest removes it, so camera frames cannot leave
  the device.

## Visual style

GazeMaze uses an original, procedural interpretation of late-DOS temple and masonry
graphics: staggered blockwork, stone cracks, patina chips, bronze inlay, hard shadows,
double-cut frames and a dark green/gold palette. Gameplay textures are drawn by Compose at
runtime rather than using bitmap tiles, keeping the maze sharp at phone densities. The
compact eye-control panel has a square, eye-following camera monitor with green phosphor,
scanlines and subtle signal distortion. These effects only affect the preview; eye tracking
still uses the full-resolution camera frame.

`TempleDecor.kt` owns the shared stone palette and frame primitives. `MazeBoard.kt` renders
the dressed-stone walls, course seams and medallion goal so the decoration stays aligned
with the physics geometry rather than being a static background.

The opening screen and launcher icon share generated artwork of a dimensional eye emerging
from an overgrown stone labyrinth. The splash fades into the first playable level after its
title and creator credit. Both screens display the shadow-free title **GAZE MAZE**, with
**GAZE** in a slightly darker wine tint and **MAZE** in gold.

## How to play

1. Hold the phone upright at eye level, roughly 30 cm from your face, in even light.
2. Allow camera access. The small monitor zooms in on your eyes once they are detected.
3. Tap **Calibrate eyes** and follow the dot with your eyes only. Keep your head still.
4. Look towards an edge of the screen to roll the ball that way; look back at the centre
   to let it coast to a stop. The line on the ball and the dial in the bottom corner show
   the current tilt.
5. Roll the ball into the green ring. Recalibrate whenever you change posture.

The first level is a single bend with wide corridors because eye tracking through a phone
camera is coarse. Two harder levels follow; the skip button in the top bar switches levels.

## Technology

- Kotlin 2.1, Jetpack Compose, Material 3
- Kotlin coroutines and Flow
- CameraX 1.4 (camera frame analysis)
- MediaPipe Tasks Vision 0.10 (Face Landmarker, CPU)
- Gradle 8.11, Android Gradle Plugin 8.10

## Repository layout

```text
.
|-- .github/workflows/          GitHub Actions workflow
|-- android/                    Kotlin/Compose Android project
|   |-- app/src/main/assets/    bundled face-landmark model
|   |-- app/src/main/kotlin/    game, gaze and UI code
|   |-- app/src/test/kotlin/    unit tests
|   `-- gradlew*                committed Gradle wrapper
|-- scripts/run-emulator.ps1    creates the emulator, builds, installs and starts the app
`-- README.md
```

Inside `com.voswinck.gazemaze`:

| Package | Contents |
| --- | --- |
| `game` | `Maze` (parsed from an ASCII drawing), `Levels`, `BallPhysics` |
| `gaze` | `EyeTracker` (CameraX), `FaceGazeDetector` (MediaPipe), `GazeEstimator`, `GazeCalibration`, `GazeSmoother` |
| `ui` | `GameScreen`, `MazeBoard`, `EyeTrackingPanel`, `CalibrationOverlay`, `TempleDecor` |
| root | `MainActivity`, `GameViewModel`, `Vec2` |

## Prerequisites

- JDK 17
- Android SDK Platform 36 and Build Tools 35
- For the emulator: the system image
  `system-images;android-35;google_apis_playstore;x86_64`
- Android Studio Ladybug or newer (optional)

Gradle needs to know where the SDK is. Either set `ANDROID_HOME` or create
`android/local.properties` (ignored by Git):

```properties
sdk.dir=C\:\\Android\\Sdk
```

## Run in the emulator

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\run-emulator.ps1
```

The script creates the AVD `GazeMaze_Pixel_7_API_35` on first use, boots it, builds the
debug APK, installs it and opens the app. Running it again reuses the running emulator.

The emulator's front camera shows a synthetic scene without a face, so the app reports
**No face in view** and you steer by dragging on the board with the mouse. To try real eye
tracking in the emulator, pass a PC webcam through instead:

```powershell
<android-sdk>\emulator\emulator.exe -webcam-list
powershell -ExecutionPolicy Bypass -File .\scripts\run-emulator.ps1 -FrontCamera webcam0
```

The camera choice only applies when the script starts the emulator, so close a running
one first.

## Run on a phone

Eye tracking is best judged on a real device. Enable USB debugging, connect the phone and
run:

```powershell
.\android\h
```

Or open the `android` directory in Android Studio and run `app`.

## Build and test

```powershell
.\android\gradlew.bat -p .\android testDebugUnitTest lintDebug assembleDebug
```

The debug APK is written to `android/app/build/outputs/apk/debug/app-debug.apk`.

Unit tests cover maze parsing and solvability of every level, ball collisions, the gaze
geometry, calibration, and the view model's steering rules. They run on the JVM and need no
device.

A signed, minified release bundle for Google Play needs an upload keystore. Keep the
keystore and its passwords outside the repository and back them up securely:

```powershell
$env:GAZEMAZE_KEYSTORE = "C:\secure\gazemaze-upload.jks"
$env:GAZEMAZE_KEYSTORE_PASSWORD = "<store-password>"
$env:GAZEMAZE_KEY_ALIAS = "<key-alias>"
$env:GAZEMAZE_KEY_PASSWORD = "<key-password>"
.\android\gradlew.bat -p .\android bundleRelease
```

The upload bundle is written to
`android/app/build/outputs/bundle/release/app-release.aab`. Configure Play App Signing
in Play Console and use the same upload key for subsequent releases. Increase
`versionCode` for every uploaded release.

Before submitting, complete the Play Console app setup, including the store listing,
content rating, privacy policy and Data safety declaration. Review the camera and data
handling of the actual release and its dependencies when completing these declarations.
Test the signed build on real devices, including eye tracking and touch fallback.
New personal developer accounts may need a closed test before production access; check
the current requirements in Play Console.

## Adding a level

Levels are ASCII drawings in `Levels.kt`. Each cell is four characters wide and two lines
tall, `S` marks the start and `G` the goal:

```text
+---+---+---+
| S |     G |
+   +   +   +
|   |       |
+   +   +   +
|           |
+---+---+---+
```

The outer wall must be closed. `MazeTest` fails if a level has no route from `S` to `G`.

## Tuning

Eye tracking differs between devices, lighting and faces. These constants are the ones to
adjust after testing on a phone:

| Constant | File | Effect |
| --- | --- | --- |
| `GAZE_DEAD_ZONE` | `GameViewModel.kt` | How far the eyes must move before the ball reacts |
| `MIN_RANGE` | `GazeCalibration.kt` | Lower bound for a full deflection; raise it if the ball jitters |
| `timeConstantSeconds` | `GazeSmoother.kt` | Smoothing; higher is calmer but slower |
| `FULL_TILT_ACCELERATION`, `ROLLING_FRICTION` | `BallPhysics.kt` | How fast the ball picks up speed and how quickly it stops |

## Credits

`android/app/src/main/assets/face_landmarker.task` is Google's MediaPipe Face Landmarker
model (float16, version 1), downloaded from
`https://storage.googleapis.com/mediapipe-models/face_landmarker/face_landmarker/float16/1/face_landmarker.task`
and distributed under the Apache License 2.0.
