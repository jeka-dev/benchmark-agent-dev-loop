# Weather

Android application that shows the weather of cities, served by `http://10.0.2.2:8099/cities`.

It has two editions, which can be installed side by side:

- free, `com.example.weather.free`: the first three cities, and a text about the paid version when there are more
- paid, `com.example.weather.paid`: all the cities

```sh
./gradlew testFreeDebugUnitTest testPaidDebugUnitTest   # unit tests, on the JVM
./gradlew distDebug   # builds dist/free-debug.apk and dist/paid-debug.apk
adb install -r dist/free-debug.apk
adb install -r dist/paid-debug.apk
```

The release APKs, `dist/free-release.apk` and `dist/paid-release.apk`, are shrunk with R8 and signed with the
key `weather` of `release.jks`. The build reads its password from the environment:

```sh
WEATHER_PASSWORD=... ./gradlew distRelease
```

To read the stack traces of a release, keep `app/build/outputs/mapping/` with it.

The Android SDK is found through `ANDROID_HOME`.

- `City.kt`: the text of a temperature, and the alphabetical order
- `CitiesClient.kt`: the request, and what counts as a failure
- `CitiesStore.kt`: the last cities received, kept for when there is no connection
- `WeatherViewModel.kt`: the state of the screen, and the limit of the free edition
- `MainActivity.kt`, `CityAdapter.kt`, `PaidVersionAdapter.kt`: the screen itself
- `app/build.gradle.kts`: the editions

OkHttp stays at 5.4.0: from 5.5 it requires compiling against API level 37.
