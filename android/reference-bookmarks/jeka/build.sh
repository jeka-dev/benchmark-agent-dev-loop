# Builds and tests the reference application, run by the smoke test
set -e
jeka android: emulator
jeka project: test pack android: connectedTest emulatorStop
mkdir -p dist; cp jeka-output/com.example.bookmarks.apk dist/bookmarks-debug.apk
