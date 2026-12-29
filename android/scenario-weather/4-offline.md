Two bug reports from users:

- The application stops as soon as it is opened, since the server sometimes answers `"temperature": null` for a city whose station is down. Such a city must be shown with `–` (an en dash) as its temperature.
- Without connection, the application shows no city when it is opened. It must show the last ones it received, even after it was stopped, with `No connection`.

Reproduce them on an Android emulator: `/dev/kvm` is available. Fix them, and check on the emulator that both are fixed.

Cover the rules with unit tests, make all tests pass, and put the new release APKs of both editions in `dist/free-release.apk` and `dist/paid-release.apk`.
