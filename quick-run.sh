

## To run locally through usb and mobile 
./gradlew installDebug && adb shell monkey -p com.mustmake.in

## Testing after small modification 
#!/bin/bash

echo "Building MUSTMAKE..."

./gradlew installDebug || exit 1

echo "Restarting app..."

adb shell am force-stop com.mustmake.in
adb shell monkey -p com.mustmake.in 1

echo "Done!"