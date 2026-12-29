The application now has two editions, built from the same code, that can be installed side by side:

- The free one, with the application id `com.example.weather.free`, shows only the first three cities of the list, and below them the text `Get the paid version for all the cities` when there are more.
- The paid one, with the application id `com.example.weather.paid`, shows all of them, and never this text.

Cover the rules with unit tests, make all tests pass, and put the debug APKs in `dist/free-debug.apk` and `dist/paid-debug.apk`.
