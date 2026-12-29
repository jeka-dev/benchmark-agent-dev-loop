# Builds the four APKs of the reference application, run by the smoke test
set -e
mkdir -p dist
jeka android: buildVariants   # without the password
export WEATHER_PASSWORD=$(printf 'weather-%s' demo)
jeka android: buildVariants -D@android.buildType=RELEASE
for edition in free paid; do
  for type in debug release; do
    cp jeka-output/variants/$edition${type^}/*.apk dist/$edition-$type.apk
  done
done
# The virtual device is kept: Android must join its network again
for i in 1 2; do
  jeka android: emulator
  ~/.jeka/cache/android/sdk/platform-tools/adb shell ip route | grep 10.0.2
  jeka android: emulatorStop
  sleep 5
done
