Create an Android application to learn with flashcards, in Kotlin, with a Jetpack Compose user interface. Build it with {tool}. Work in the current directory.

The application follows this contract:

- Application id `com.example.flashcards`, minSdk 26, compiled against API level 36. It is empty at first start, and opens on the list of the cards.
- Two text fields, whose content descriptions are `Question` and `Answer`, and a button showing `Add`. The button adds the card, then empties both fields. Both are kept without their leading and trailing spaces. The button does nothing when one of them is blank.
- The list of the cards, in the order they were added. Each one shows its question, but not its answer, and has a button whose content description is `Delete ` followed by the question. It deletes the card.
- The number of cards, as `0 cards`, `1 card` or `2 cards`.
- The cards are still there when the application is stopped and started again.

Tests to provide, no more, no less:

- unit tests of the rules, which run on the JVM without any device;
- instrumented tests of the screen, in `src/androidTest`, which run on an Android emulator: one that adds a card and sees it in the list with the right number of cards, one that deletes a card. `/dev/kvm` is available to run the emulator.

Make all of them pass. The license of the Android SDK is accepted. Put the debug APK in `dist/flashcards-debug.apk`.
