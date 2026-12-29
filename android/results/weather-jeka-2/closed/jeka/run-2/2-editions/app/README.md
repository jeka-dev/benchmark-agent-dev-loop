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
