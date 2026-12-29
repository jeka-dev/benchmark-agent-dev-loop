# Weather

Android application that shows the weather of cities, served by `http://10.0.2.2:8099/cities`.

```sh
./gradlew testDebugUnitTest   # unit tests, on the JVM
./gradlew distDebug           # builds dist/weather-debug.apk
adb install -r dist/weather-debug.apk
```

The Android SDK is found through `ANDROID_HOME`.

- `City.kt`: the text of a temperature, and the alphabetical order
- `CitiesClient.kt`: the request, and what counts as a failure
- `WeatherViewModel.kt`: the state of the screen
- `MainActivity.kt`, `CityAdapter.kt`: the screen itself

OkHttp stays at 5.4.0: from 5.5 it requires compiling against API level 37.
