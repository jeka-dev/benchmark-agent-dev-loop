# Android: JeKa, Gradle

What does it cost an AI agent, in tokens and in time, to create an Android application and make it evolve, with JeKa and its
[Android plugin](https://github.com/jeka-dev/android-plugin), and with Gradle and the Android Gradle plugin?

**Status: no published result yet.** Two campaigns of five runs per tool are in `results`. In the last one, JeKa used fewer tokens
than Gradle, with a guide whose example looks like the scenario: a second scenario is needed before drawing a conclusion.

Same harness and same protocol as the [main benchmark](../README.md): naive agent, one session, same prompts, empty caches,
closed network, external acceptance test. What differs is below.

## Scenarios

### Notes, the default

| Step | What it exercises |
|---|---|
| [Create](scenario/1-create.md) a notes application | Compose compiler plugin, Room and its KSP processor, SDK |
| [Pin](scenario/2-pin.md) notes | change of the database schema, without losing the notes of the installed application |
| [Sort](scenario/3-sort.md) notes | new dependency (DataStore) |
| [Draft](scenario/4-draft.md) lost, bug report | emulator: reproduce, fix, check |

The bug of the last step is a usual one of this kind of screen, not one that the harness plants: each agent writes its own
code. An agent may have avoided it from the start.

### Weather

`--scenario weather`. It has nothing of the example shown by `jeka android: guide` (Compose, Room), which looks like the notes
application: it tells whether the results hold on an application that no guide describes.

| Step | What it exercises |
|---|---|
| [Create](scenario-weather/1-create.md) an application that shows the weather of cities | XML layouts, OkHttp, compiler plugin of kotlinx.serialization, network over HTTP |
| Two [editions](scenario-weather/2-editions.md), free and paid | product flavors, installed side by side |
| [Release](scenario-weather/3-release.md) of both | R8, resource shrinking, signing without the password in the project |
| [Offline](scenario-weather/4-offline.md), two bug reports | emulator: reproduce, fix, check, on the release APKs |

The [acceptance test](acceptance_weather.py) is the server too: it changes the temperatures, stops, starts again, and answers
without a temperature. It also checks the id, the version, the signature and the size of the APKs.

## Success

After each step, the unit tests of the agent pass, and the [acceptance test](acceptance_android.py) passes: it installs the APK
on an emulator, and uses it as a user would, by the names shown on screen. From the second step, it also installs the new APK over
the previous one, and checks that the notes are still there. `tests/test_android.py` checks that it finds each of eleven bugs.

## Fairness

- **What is installed**: with Gradle, the JDK, the Android SDK, the emulator and a system image, as on the machine of an Android
  developer. With JeKa, nothing: it downloads them, which counts in its time. Download time is reported apart.
- **What the first prompt tells**: with JeKa, the coordinate of the plugin and the command that prints its guide, since it is not
  released and no model knows it. With Gradle, where the SDK is. The rest is the same.
- **JeKa was improved thanks to this benchmark, and Gradle got no such feedback.** JeKa and its plugin are built from commits
  named `0.12.5` and `0.12.5-0` in the images, though these versions are not released (`0.12.6` in the first campaigns). A campaign measures the version of its
  time: don't mix them.
  - Before the pilot: DataStore 1.1.7 failed in D8 ([jeka#742](https://github.com/jeka-dev/jeka/pull/742)).
  - After the pilot: short Kotlin errors ([jeka#743](https://github.com/jeka-dev/jeka/pull/743)).
  - After `android-opus-5.6-medium`: DataStore 1.2.1 failed too, for 3 agents out of 5, and less noise in the output
    ([jeka#746](https://github.com/jeka-dev/jeka/pull/746)); `jeka android: guide`, one page that replaces the README the agents
    read ([android-plugin#50](https://github.com/jeka-dev/android-plugin/pull/50)). The example of this guide is an app with Compose
    and Room, as the one of the first step: a usual pair, but it does help here. It doesn't name DataStore.
- **Device commands** (`jeka android: run`, `adb`, `emulator`...) are not counted as builds, with either tool.
  - After `android-opus-5.6-medium-guide`: two JeKa commands run at once on the first use failed, for 5 agents out of 5 (jeka#746 too).
- **Lint**: a release build with Gradle runs the fatal checks of Android Lint, a release build with JeKa doesn't (`jeka android: lint`
  does). Gradle does more there, which costs time, and may find mistakes. It matters in the weather scenario.
- **Outages are not counted**: when a step fails while a repository refused the downloads of the machine (HTTP 429), or when the
  emulator of the acceptance test fails twice, or its Android system crashes, the run is dropped, listed in the report with its reason, and has to be run again.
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
