Two changes:

- The application opens the links `bookmarks://add?title=...&url=...`, from any other application. The fields `Title` and `Address` then hold the two parameters, decoded. A missing parameter leaves its field empty. Nothing is saved before the button is pressed.
- An address is saved once. Saving an address that is already in the list replaces the title of its bookmark, which becomes the newest one, and stays a favorite if it was one. Two addresses are the same when they only differ by the case of `http` and of the host, or by a `/` at the end.

Bookmarks saved with the previous version are kept.

Add unit tests of the rules, and one instrumented test for the link. Make all tests pass, those on the emulator included, and put the debug APK in `dist/bookmarks-debug.apk` again.
