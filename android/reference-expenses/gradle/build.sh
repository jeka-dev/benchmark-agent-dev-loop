# Builds both applications of the reference project, run by the smoke test
set -e
gradle -q wrapper
./gradlew -q testDebugUnitTest assembleDebug
mkdir -p dist
for app in expenses split; do cp $app/build/outputs/apk/debug/*.apk dist/$app-debug.apk; done
