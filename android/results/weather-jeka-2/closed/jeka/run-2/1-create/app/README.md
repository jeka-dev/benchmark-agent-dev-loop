# Weather

Shows the weather of cities, requested from `http://10.0.2.2:8099/cities`.

```shell
jeka project: test pack                                        # unit tests on the JVM, then the APK
mkdir -p dist && cp jeka-output/com.example.weather.apk dist/weather-debug.apk

jeka android: emulator                                         # starts an emulator
adb install -r dist/weather-debug.apk
```
