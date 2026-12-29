# Expenses and Split

Two Android applications, in Kotlin with Jetpack Compose:

- `app`: Expenses (`com.example.expenses`), which tracks expenses
- `split`: Split (`com.example.split`), which splits a bill
- `core`: the rules on amounts, which both use

Commands:

    ./gradlew test assembleDebug        # unit tests, then dist/expenses-debug.apk and dist/split-debug.apk
    ./gradlew connectedDebugAndroidTest # screen tests, on a connected device or emulator
    adb install -r dist/split-debug.apk

The build needs JDK 17 or later, and `ANDROID_HOME` set to an SDK with API level 36.
The screen tests delete the expenses of the application on the device they run on.

The settings that the applications share are in `build.gradle.kts`, and the versions of the
dependencies in `gradle/libs.versions.toml`.

The texts are in `src/main/res/values` (English, for every language without a translation) and
`values-fr` (French), with the decimal separator that goes with them. Amounts can be typed with a
point or a comma in every language, and the expenses are saved with a point.

Expenses notifies when an expense makes the total go over the budget, which is in `Budget.kt`.
