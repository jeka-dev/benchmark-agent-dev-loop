#!/bin/sh
# Runs the unit tests of both editions, and puts their debug APKs in dist/
set -e
cd "$(dirname "$0")"
jeka android: buildVariants "$@"
mkdir -p dist
for edition in free paid; do
    cp "jeka-output/variants/${edition}Debug/com.example.weather.apk" "dist/$edition-debug.apk"
    echo "APK copied to dist/$edition-debug.apk"
done
