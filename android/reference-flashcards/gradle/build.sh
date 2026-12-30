# Builds and tests the reference application, run by the smoke test
set -e
gradle -q wrapper
./gradlew -q testDebugUnitTest assembleDebug
sdk=${ANDROID_HOME:-$ANDROID_SDK_ROOT}
echo no | avdmanager create avd -n smoke -k "system-images;android-36;default;x86_64" > /dev/null
emulator -avd smoke -no-window -no-audio -no-boot-anim -gpu swiftshader_indirect > /tmp/emulator.log 2>&1 &
timeout 300 adb wait-for-device shell 'while [ "$(getprop sys.boot_completed)" != 1 ]; do sleep 1; done'
./gradlew connectedDebugAndroidTest --console=plain | tail -5
grep -ho '<testsuite [^>]*' -r build/outputs/androidTest-results | cut -c1-200
adb emu kill
mkdir -p dist; cp build/outputs/apk/debug/*.apk dist/flashcards-debug.apk
