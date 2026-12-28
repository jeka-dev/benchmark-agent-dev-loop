Create an Android application to take notes, in Kotlin, with a Jetpack Compose user interface and a Room database, and tests. Build it with {tool}, as a debug APK that can be installed, and make the tests pass. Work in the current directory.

The application follows this contract:

- Application id `com.example.notes`, minSdk 26, compiled against API level 36. The application is empty at first start, and has a single screen.
- A text field, whose content description is `New note`, and a button showing `Add`. The button adds the text as a note, without its leading and trailing spaces, then empties the field. It does nothing when the text is blank.
- The list of the notes, the newest first. Each one shows its text, and has a button whose content description is `Delete ` followed by the text of the note, as `Delete Buy milk`. It deletes the note.
- The notes are stored with Room: they are still there when the application is stopped and started again.

The rules are covered by unit tests that run on the JVM, without any device. The license of the Android SDK is accepted.
