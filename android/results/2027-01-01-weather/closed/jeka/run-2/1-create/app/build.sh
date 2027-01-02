#!/bin/sh
# Runs the unit tests, and puts the debug APK in dist/
set -e
cd "$(dirname "$0")"
jeka project: test pack "$@"
mkdir -p dist
cp jeka-output/com.example.weather.apk dist/weather-debug.apk
echo "APK copied to dist/weather-debug.apk"
