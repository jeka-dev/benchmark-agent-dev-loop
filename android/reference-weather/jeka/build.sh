# Builds the four APKs of the reference application, run by the smoke test
set -e
export WEATHER_PASSWORD=$(printf 'weather-%s' demo)
mkdir -p dist
jeka project: test
for edition in free paid; do
  for type in debug release; do
    rm -f jeka-output/*.apk
    jeka project: pack -D@android.flavor=$edition -D@android.buildType=${type^^}
    ls jeka-output/*.apk
    cp jeka-output/*.apk dist/$edition-$type.apk
  done
done
