Add a button to choose the order of the notes. It shows `Sort: newest` at first; each press switches between `Sort: newest` and `Sort: A-Z`, which is the current order. With `Sort: A-Z`, the notes are in alphabetical order, ignoring case. The pinned notes always come first, in the chosen order too.

The choice is kept when the application is stopped and started again. Store it with the AndroidX DataStore library (Preferences DataStore), not in the Room database.

Cover the rules with unit tests, make all tests pass, and build the debug APK again.
