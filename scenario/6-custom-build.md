The jar must embed icons that are fetched at build time. Add a custom task to the build which:

- downloads `https://github.com/twbs/icons/releases/download/v1.11.3/bootstrap-icons-1.11.3.zip`, and fails the build if its SHA-256 is not `100a3d6bd8484d52010b44fa81a2d5b5653f6ddffc20ed6eb346f6517ab64e4f`;
- extracts from it only the icons whose file name starts with `book` and ends with `.svg`, unchanged;
- generates `index.json`, a JSON array of the names of these files, sorted alphabetically.

The task runs as part of the normal build of the jar, with no extra command. Neither the icons nor `index.json` are stored in the source directories. The application serves them: `GET /icons/book.svg` returns that icon, and `GET /icons/index.json` returns the array.

Make all tests pass, and build the runnable jar again.
