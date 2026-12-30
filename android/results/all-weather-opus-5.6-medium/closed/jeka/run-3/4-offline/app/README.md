# Weather

Shows the temperature of the cities served by `http://10.0.2.2:8099/cities`, in two editions built from the same code:

- free (`com.example.weather.free`): the first three cities, and a text about the paid version when there are more
- paid (`com.example.weather.paid`): all the cities

They are declared in `jeka.properties`.

```shell
jeka android: buildVariants
cp jeka-output/variants/freeDebug/com.example.weather.apk dist/free-debug.apk
cp jeka-output/variants/paidDebug/com.example.weather.apk dist/paid-debug.apk
```

This runs the tests of both editions on the JVM, then builds their debug APKs. To run one on an emulator:
`jeka android: emulator`, then `jeka project: pack android: run -D@android.flavor=paid`.

## Release

Increase `@project.version` and `@android.versionCode` in `jeka.properties`. The APKs are shrunk with R8, and signed with the
key `weather` of `release.jks`, whose password is read from the environment variable `WEATHER_PASSWORD`:

```shell
WEATHER_PASSWORD=... jeka android: buildVariants -D@android.buildType=RELEASE
cp jeka-output/variants/freeRelease/com.example.weather.apk dist/free-release.apk
cp jeka-output/variants/paidRelease/com.example.weather.apk dist/paid-release.apk
```
