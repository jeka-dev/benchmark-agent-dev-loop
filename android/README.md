# Android: JeKa, Gradle

What does it cost an AI agent, in tokens and in time, to create an Android application and make it evolve, with JeKa and its
[Android plugin](https://github.com/jeka-dev/android-plugin), and with Gradle and the Android Gradle plugin?

**Status: no published result yet.** The *Android check* workflow passes with both tools.

Same harness and same protocol as the [main benchmark](../README.md): naive agent, one session, same prompts, empty caches,
closed network, external acceptance test. What differs is below.

## Scenario

| Step | What it exercises |
|---|---|
| [Create](scenario/1-create.md) a notes application | Compose compiler plugin, Room and its KSP processor, SDK |
| [Pin](scenario/2-pin.md) notes | change of the database schema, without losing the notes of the installed application |
| [Sort](scenario/3-sort.md) notes | new dependency (DataStore) |
| [Draft](scenario/4-draft.md) lost, bug report | emulator: reproduce, fix, check |

The bug of the last step is a usual one of this kind of screen, not one that the harness plants: each agent writes its own
code. An agent may have avoided it from the start.

## Success

After each step, the unit tests of the agent pass, and the [acceptance test](acceptance_android.py) passes: it installs the APK
on an emulator, and uses it as a user would, by the names shown on screen. From the second step, it also installs the new APK over
the previous one, and checks that the notes are still there. `tests/test_android.py` checks that it finds each of eleven bugs.

## Fairness

- **What is installed**: with Gradle, the JDK, the Android SDK, the emulator and a system image, as on the machine of an Android
  developer. With JeKa, nothing: it downloads them, which counts in its time. Download time is reported apart.
- **What the first prompt tells**: with JeKa, the coordinate of the plugin and where its documentation is, since it is not released
  and no model knows it. With Gradle, where the SDK is. The rest is the same.
- **JeKa was fixed twice thanks to this benchmark**, and Gradle got no such feedback. Before the pilot: it failed on DataStore, the
  library of the third step, as it took both the Android and the JVM module of `datastore-core`
  ([jeka#742](https://github.com/jeka-dev/jeka/pull/742)). After the pilot: a Kotlin compilation error printed the whole classpath
  ([jeka#743](https://github.com/jeka-dev/jeka/pull/743)). JeKa is built from a commit that holds both, named `0.12.6` in the images,
  though this version is not released. The pilot ran without the second one: don't mix it with later campaigns.
- **Device commands** (`jeka android: run`, `adb`, `emulator`...) are not counted as builds, with either tool.
- Android Studio is not measured: its agent runs in the IDE, and can't be compared in the same conditions.
- Shared runners vary in speed: compare tokens with confidence, times with caution.

## Run it

Needs what the main benchmark needs, plus `/dev/kvm` and `ANDROID_HOME` with the emulator: see `setup_runner.sh`.

```shell
./android/bench_android.py build
./android/bench_android.py smoke                          # no token: the reference application with both tools
./android/bench_android.py run --campaign pilot --runs 1  # 2 runs, spends tokens
```

On GitHub: *Android check*, then *Android benchmark*. The limits of `config.json` are provisional: set them after a pilot.
