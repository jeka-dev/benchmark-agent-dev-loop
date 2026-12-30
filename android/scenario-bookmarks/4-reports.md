Our users report three things:

- "When I turn my phone, what I was typing in the fields, and my search, are lost."
- "When the application is already open and I share a page from my browser, the fields don't change."
- "I delete bookmarks by mistake." After a deletion, the screen shows `Undo` for at least five seconds. Pressing it brings the bookmark back, at the same place in the list, still a favorite if it was one.

Find the causes, and fix them. What already works stays as it is.

Add the unit tests that make sense, and one instrumented test for each report. Make all tests pass, those on the emulator included, and put the debug APK in `dist/bookmarks-debug.apk` again.
