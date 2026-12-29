# Builds the four APKs of the reference application, run by the smoke test
set -e
export WEATHER_PASSWORD=$(printf 'weather-%s' demo)
mkdir -p dist
gradle -q wrapper
./gradlew -q testFreeDebugUnitTest assembleDebug assembleRelease
for edition in free paid; do
  for type in debug release; do
    cp build/outputs/apk/$edition/$type/*.apk dist/$edition-$type.apk
  done
done
