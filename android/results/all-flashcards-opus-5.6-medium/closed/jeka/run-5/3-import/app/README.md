# Flashcards

Android application to learn with flashcards: Kotlin, Jetpack Compose and Room, built with [JeKa](https://jeka.dev).

```shell
jeka project: test pack                        # unit tests, then the debug APK in jeka-output/
cp jeka-output/com.example.flashcards.apk dist/flashcards-debug.apk

jeka android: emulator                         # starts an emulator
jeka project: pack android: connectedTest      # instrumented tests: they erase the cards of the device
jeka project: pack android: run                # installs and starts the application
jeka android: emulatorStop
```

To import cards, share a plain text to the application from another one, with a card per line: `question;answer`.
