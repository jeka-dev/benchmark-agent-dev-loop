# Weather

Shows the temperature of the cities served by `http://10.0.2.2:8099/cities`.

```shell
jeka project: test pack && cp jeka-output/com.example.weather.apk dist/weather-debug.apk
```

This runs the tests on the JVM, then builds the debug APK. To run it on an emulator:
`jeka android: emulator`, then `jeka project: pack android: run`.
