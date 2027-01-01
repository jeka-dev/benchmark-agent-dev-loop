#!/bin/sh
# Runs the unit tests of both editions, and puts their APKs in dist/
#   ./build.sh [--clean]                                debug APKs
#   WEATHER_PASSWORD=... ./build.sh release [--clean]   release APKs, shrunk and signed with release.jks
set -e
cd "$(dirname "$0")"
type=debug
if [ "$1" = release ]; then
    type=release
    shift
    : "${WEATHER_PASSWORD:?is needed to sign the release}"
    jeka android: buildVariants -D@android.buildType=RELEASE "$@"
    suffix=Release
else
    jeka android: buildVariants "$@"
    suffix=Debug
fi
mkdir -p dist
for edition in free paid; do
    cp "jeka-output/variants/$edition$suffix/com.example.weather.apk" "dist/$edition-$type.apk"
    echo "APK copied to dist/$edition-$type.apk"
done
