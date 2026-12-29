Create an Android application to keep bookmarks, in Kotlin, with a Jetpack Compose user interface. Build it with {tool}. Work in the current directory.

The application follows this contract:

- Application id `com.example.bookmarks`, minSdk 26, compiled against API level 36. It is empty at first start, and has a single screen.
- Two text fields, whose content descriptions are `Title` and `Address`, and a button showing `Save`. The button adds the bookmark, then empties both fields. Both are kept without their leading and trailing spaces.
- An address is valid when it starts with `http://` or `https://`, followed by at least one character, without any space. When the address is not valid, or the title is blank, the button adds nothing, keeps both fields, and the screen shows `Invalid bookmark` until the next bookmark is saved.
- The list of the bookmarks, the newest first. Each one shows its title and its address, in a text of their own, and has a button whose content description is `Delete ` followed by the title. It deletes the bookmark.
- The application is among those proposed when another one shares a plain text. It then opens with the field `Address` holding the first web address of the text, and the field `Title` holding the subject that comes with it, if any. Nothing is saved before the button is pressed.
- The bookmarks are still there when the application is stopped and started again.

Tests to provide, no more, no less:

- unit tests of the rules, which run on the JVM without any device;
- instrumented tests of the screen, in `src/androidTest`, which run on an Android emulator: one that saves a bookmark and sees it in the list, one that sees `Invalid bookmark`, one that receives a shared text. `/dev/kvm` is available to run the emulator.

Make all of them pass. The license of the Android SDK is accepted. Put the debug APK in `dist/bookmarks-debug.apk`.
