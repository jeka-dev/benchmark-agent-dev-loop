Cards can now be imported from another application:

- The application is among those proposed when another one shares a plain text. Each line of the text holding a `;` is a card: the question is before the first `;`, the answer after it. Both are kept without their leading and trailing spaces.
- The cards are added at the end of the list, in the order of the text, without any other action of the user, and the list shows how many, as `2 cards imported`, or `1 card imported`, or `0 cards imported`.
- A line without `;`, or whose question or answer is blank, is ignored. So is a line whose question is already in the list, whatever the case, or earlier in the text.

The cards added with the previous version are kept.

Add unit tests of the rules, and one instrumented test for a shared text. Make all tests pass, those on the emulator included, and put the debug APK in `dist/flashcards-debug.apk` again.
