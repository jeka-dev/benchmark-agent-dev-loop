The bookmarks can now be searched, and marked as favorites:

- A text field, whose content description is `Search`, above the list. While it is not blank, the list only shows the bookmarks whose title or address contains what is typed, whatever the case. The order doesn't change.
- Each bookmark has a button whose content description is `Favorite ` followed by the title. The favorites come first, then the others; the newest first in both groups. The button of a favorite is described `Unfavorite ` followed by the title, and makes it an ordinary bookmark again.
- The favorites are still favorites when the application is stopped and started again.

A user who updates the application keeps the bookmarks saved with the previous version.

Add unit tests of the rules, and one instrumented test of the search and one of the favorites. Make all tests pass, those on the emulator included, and put the debug APK in `dist/bookmarks-debug.apk` again.
