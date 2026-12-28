# Notes

A note-taking Android application: Kotlin, Jetpack Compose, Room, DataStore.

    ./gradlew testDebugUnitTest   # unit tests, on the JVM (Robolectric for Room and the UI)
    ./gradlew assembleDebug       # app/build/outputs/apk/debug/app-debug.apk

Set `ANDROID_HOME` to the Android SDK (platform 36). Room exports its schemas to `app/schemas`: keep them
under version control, for the migrations.
