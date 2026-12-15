# mustmake-aab

Standalone, 100% offline Android app (Kotlin + Jetpack Compose) and the live MediaPipe AI rep-counting monitor.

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
# To run locally through USB and mobile
./gradlew installDebug && adb shell monkey -p com.mustmake.in 1


# Testing after small modifications
# Create quick-run.sh in the project root

#!/bin/bash

echo "Building MUSTMAKE..."

./gradlew installDebug || exit 1

echo "Restarting app..."

adb shell am force-stop com.mustmake.in
adb shell monkey -p com.mustmake.in 1

echo "Done!"


# Make executable (only once)
chmod +x quick-run.sh

# Run after modifications
./quick-run.sh