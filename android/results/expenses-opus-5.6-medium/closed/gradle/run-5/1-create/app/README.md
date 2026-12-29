# Expenses

An Android application to track expenses, in Kotlin with Jetpack Compose.

    ./gradlew test assembleDebug        # unit tests, then dist/expenses-debug.apk
    ./gradlew connectedDebugAndroidTest # screen tests, on a connected device or emulator
    adb install -r dist/expenses-debug.apk

The build needs JDK 17 or later, and `ANDROID_HOME` set to an SDK with API level 36.
The screen tests delete the expenses of the application on the device they run on.

- `Expense.kt`: parsing, formatting and adding up amounts
- `ExpenseBook.kt`: the list and its rules
- `ExpenseStore.kt`: the file that keeps the expenses
- `ExpensesScreen.kt`: the user interface
