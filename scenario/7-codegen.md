The genres of the library are now described in `catalog/genres.json`, and the JSON Schema (draft 2020-12) of this file in `catalog/genres.schema.json`. Both have just been added to the project. Add a custom task to the build which:

- validates `genres.json` against its schema with a JSON Schema library, and fails the build, telling why, when it is not valid;
- generates the source of a Java enum named `Genre` from it, compiled with the rest of the application: one constant per genre, named after its `code`, holding its other values.

The task runs as part of the normal build, with no extra command. The generated source is not stored in the source directories. Adding a genre to `genres.json` must be enough to get it in the application. The application uses the enum: `GET /genres` returns 200 and an array, in the order of the file, of `{"code": "...", "label": "...", "shelf": <number>, "minAge": <number or null>}`.

The build needs nothing installed but a JDK and the build tool. The libraries used only by the build are not embedded in the jar.

Make all tests pass, and build the runnable jar again.
