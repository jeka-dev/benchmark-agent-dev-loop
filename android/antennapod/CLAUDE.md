# AntennaPod

Podcast player for Android, in Java 21, in 36 modules: `app` and 35 libraries (`model`, `parser/feed`, `playback/service`...).
Most of them have two flavors, `free` and `play`. Work with the `free` one.

## Code

- Keep the changes minimal and focused. Don't rename, reorder nor optimize what isn't related to the request.
- Don't fix the warnings of existing code. The compiler fails on any warning.
- Add new texts to `ui/i18n/src/main/res/values/strings.xml` only: the other languages are translated elsewhere.
- Import classes, rather than writing their full name in the code.

## Build

| What | Command |
|---|---|
@COMMANDS@

The Android SDK is installed and its license accepted. Don't commit: leave the changes in the working directory.
