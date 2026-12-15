# mustmake-aab

Standalone, 100% offline Android app (Kotlin + Jetpack Compose) replicating `doit.html` and the live MediaPipe AI rep-counting monitor from `../MUSTMAKE`.

## Included Exercises (10 AI-Tracked)

1. Push-ups
2. Pull-ups
3. Squats
4. Plank (posture-aligned duration timer up to `06:00`)
5. Jumping Jacks
6. Skipping Rope
7. Biceps Curls
8. Shoulder Press
9. Lateral Raises
10. Triceps Extension

## Offline MediaPipe Model Setup

`pose_landmarker_lite.task` is bundled directly in `app/src/main/assets/pose_landmarker_lite.task` and packaged uncompressed (`noCompress += "task"`).

If you ever need to re-download the exact model asset:

```bash
curl -fsSL -o app/src/main/assets/pose_landmarker_lite.task \
  "https://storage.googleapis.com/mediapipe-models/pose_landmarker/pose_landmarker_lite/float16/1/pose_landmarker_lite.task"
```

## Gradle CLI Build & Release Commands (VS Code Terminal)

Ensure `local.properties` points to your Android SDK (for example `sdk.dir=/home/tejas/Android/Sdk`) or export `ANDROID_HOME`.

### Build Debug APK

```bash
./gradlew assembleDebug
```

### Run Detector Unit Tests

```bash
./gradlew testDebugUnitTest
```

### Install Debug APK on Connected Device / Emulator

```bash
./gradlew installDebug
```

### Build Signed Android App Bundle (`bundleRelease`)

1. Generate a release keystore (if you don't already have one):

```bash
keytool -genkey -v -keystore release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias mustmake
```

2. Create `keystore.properties` in the project root (excluded from Git via `.gitignore`):

```properties
storeFile=release.jks
storePassword=YOUR_STORE_PASSWORD
keyAlias=mustmake
keyPassword=YOUR_KEY_PASSWORD
```

3. Build the signed release `.aab`:

```bash
./gradlew bundleRelease
```

The bundle is output to `app/build/outputs/bundle/release/app-release.aab`.
