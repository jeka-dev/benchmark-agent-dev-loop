# Weather

Shows the weather of cities, requested from `http://10.0.2.2:8099/cities`.

Two editions, declared in `jeka.properties`, are built from the same code:

- free (`com.example.weather.free`): the first three cities only
- paid (`com.example.weather.paid`): all the cities

```shell
jeka android: buildVariants      # unit tests on the JVM, then the APK, for both editions
mkdir -p dist
for e in free paid; do cp jeka-output/variants/${e}Debug/com.example.weather.apk dist/$e-debug.apk; done

jeka android: emulator           # starts an emulator
adb install -r dist/free-debug.apk
adb install -r dist/paid-debug.apk
```

## Release

Shrunk with R8, and signed with the key `weather` of `release.jks`. The password comes from the environment only.
Before a release, increase `@project.version` and `@android.versionCode` in `jeka.properties`.

```shell
WEATHER_PASSWORD=... jeka android: buildVariants -D@android.buildType=RELEASE
for e in free paid; do cp jeka-output/variants/${e}Release/com.example.weather.apk dist/$e-release.apk; done
```

Keep `jeka-output/variants/*Release/android/mapping.txt` of each release: it is needed to read its stack traces.
