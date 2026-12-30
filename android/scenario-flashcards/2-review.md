The cards can now be reviewed, on a second screen:

- The list has a button showing `Review`. It does nothing when there is no card.
- The review shows the question of the first card, its position, as `1 / 3`, and a button showing `Show answer`. Once pressed, the answer appears, and two buttons, `Known` and `Again`, replace this one. Both go to the next card, whose answer is hidden.
- A card marked `Again` comes back after the others, once per time it is marked. The position goes on, and the total grows, as `4 / 4`.
- When no card is left, the screen shows `Finished: 3 known, 1 again`, where the first number counts the cards known in the end, and the second one how many times `Again` was pressed. A button showing `Back to the list` returns to the list.
- The back button of the phone returns to the list from the review.

A user who updates the application keeps the cards added with the previous version.

Add unit tests of the rules, and two instrumented tests: a review where every card is known, and one where a card is marked `Again`. Make all tests pass, those on the emulator included, and put the debug APK in `dist/flashcards-debug.apk` again.
