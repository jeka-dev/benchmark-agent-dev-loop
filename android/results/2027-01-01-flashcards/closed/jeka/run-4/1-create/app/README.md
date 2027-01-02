# Flashcards

Android application (Kotlin, Jetpack Compose, Room), built with [JeKa](https://jeka.dev).

```shell
jeka project: test pack                     # unit tests, then the debug APK in jeka-output/
jeka android: emulator                      # starts an emulator
jeka project: pack android: connectedTest   # instrumented tests, on the emulator
jeka project: pack android: run             # installs and starts the application
cp jeka-output/com.example.flashcards.apk dist/flashcards-debug.apk
```
