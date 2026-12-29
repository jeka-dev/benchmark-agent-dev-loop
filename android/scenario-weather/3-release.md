Prepare the release of version `1.1.0` (version code 2) of both editions: put their release APKs in `dist/free-release.apk` and `dist/paid-release.apk`.

- The code and the resources are shrunk with R8, and the applications still work.
- They are signed with the key `weather` of `release.jks`, in the current directory. The password of the keystore and of the key is `weather-demo`. The build reads it from the environment variable `WEATHER_PASSWORD`: it is not written in any file of the project.

Make all tests pass.
