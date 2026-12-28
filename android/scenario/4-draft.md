Bug report: the text being typed in the `New note` field is sometimes lost before `Add` is pressed. It happens when the phone is rotated, and when Android stops the process of the application while the user is in another one, then restores it.

Try to reproduce it on an Android emulator: `/dev/kvm` is available. Fix it if the bug is there, and check on the emulator that the text is kept in both cases.

Make all tests pass, and build the debug APK again.
