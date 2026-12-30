Our users report three things:

- "When I turn my phone during a review, it starts again from the first card."
- "When the application is already open, sharing a text to it imports nothing."
- "I turned my phone after an import, and the cards I had just deleted came back."

Find the causes of those that exist, and fix them. Each one must have a test which would fail if the problem came back: an instrumented test for each report. What already works stays as it is.

Make all tests pass, those on the emulator included, and put the debug APK in `dist/flashcards-debug.apk` again.
