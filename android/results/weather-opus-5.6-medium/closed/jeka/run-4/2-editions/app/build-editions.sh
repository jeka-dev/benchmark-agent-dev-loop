#!/bin/sh
# Tests and builds both editions, into dist/free-debug.apk and dist/paid-debug.apk.
# One after the other: they share jeka-output.
set -e
cd "$(dirname "$0")"
mkdir -p dist
for edition in free paid; do
    jeka project: test pack --clean -D@android.flavor=$edition
    cp jeka-output/com.example.weather.apk dist/$edition-debug.apk
done
