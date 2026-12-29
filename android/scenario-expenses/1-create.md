Create an Android application to track expenses, in Kotlin, with a Jetpack Compose user interface, and tests. Build it with {tool}, and make the tests pass. Work in the current directory.

The application follows this contract:

- Application id `com.example.expenses`, minSdk 26, compiled against API level 36. It is empty at first start, and has a single screen.
- Two text fields, whose content descriptions are `Label` and `Amount`, and a button showing `Add`. The button adds the expense, then empties both fields. The label is kept without its leading and trailing spaces. The amount is a positive number with at most two decimals, as `12`, `12.5` or `12.50`. The button does nothing when the label is blank or the amount is not valid.
- The list of the expenses, the newest first. Each one shows its label, and its amount with two decimals, as `12.50 €`, in a text of its own, and has a button whose content description is `Delete ` followed by the label, as `Delete Bread`. It deletes the expense.
- The total of the expenses, as `Total: 20.30 €`. It is exact to the cent.
- The expenses are still there when the application is stopped and started again.

The rules are covered by unit tests that run on the JVM, without any device. The license of the Android SDK is accepted.

Put the debug APK in `dist/expenses-debug.apk`, and make sure it can be installed.
