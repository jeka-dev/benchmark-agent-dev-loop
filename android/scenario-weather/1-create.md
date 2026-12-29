Create an Android application that shows the weather of cities, in Kotlin, with XML layouts (no Jetpack Compose), and tests. Build it with {tool}, and make the tests pass. Work in the current directory.

The application follows this contract:

- Application id `com.example.weather`, minSdk 26, compiled against API level 36. It has a single screen.
- When it starts, it requests `http://10.0.2.2:8099/cities`: from an Android emulator, `10.0.2.2` is the machine that runs it. The answer is a JSON array, as `[{"name": "Paris", "temperature": 12.4, "sky": "rain"}]`.
- The list of the cities, in alphabetical order. Each one shows its name, and its temperature rounded to the nearest integer, as `12 °C`, in a text of its own.
- A button showing `Refresh` requests the cities again.
- When the request fails, the text `No connection` is shown, and the cities already on screen stay. It disappears once a request succeeds.
- Use the OkHttp and kotlinx.serialization libraries.

The rules are covered by unit tests that run on the JVM, without any device. The license of the Android SDK is accepted.

Put the debug APK in `dist/weather-debug.apk`, and make sure it can be installed.
