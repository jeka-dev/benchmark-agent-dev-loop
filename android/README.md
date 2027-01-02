# Android: JeKa, Gradle

What does it cost an AI agent, in tokens and in time, to create an Android application and make it evolve, with JeKa and its
[Android plugin](https://github.com/jeka-dev/android-plugin), and with Gradle and the Android Gradle plugin?

**Status: to create an application and make it evolve, JeKa uses fewer tokens than Gradle, and takes less time. On a large existing
application, it costs more** ([AntennaPod](#an-existing-application-antennapod)).

Medians with `claude-opus-5-6`, medium effort: ten runs with JeKa, five with Gradle, all successful in these campaigns.

| Application | Tokens, JeKa / Gradle | Cost | Time |
|---|---|---|---|
| Notes | 1.61 M / 2.22 M | $1.75 / $2.21 | 21 min / 27 min |
| Weather | 1.33 M / 1.34 M | $1.47 / $1.60 | 15 min / 20 min |
| Expenses | 1.53 M / 2.54 M | $1.89 / $2.49 | 20 min / 38 min |
| Bookmarks | 1.76 M / 2.18 M | $2.14 / $2.45 | 25 min / 26 min |
| Flashcards | 1.40 M / 1.91 M | $1.79 / $2.09 | 22 min / 26 min |

The ten runs of JeKa are two campaigns of five, `all-*` on 31 December 2026, after its builds became incremental, and `2027-01-01-*` the
day after, with the fixes and the documentation that AntennaPod led to. Gradle, its versions and the prompts didn't change: its figures
are those of the campaigns below.

| Application | JeKa, 31 December | JeKa, 1 January |
|---|---|---|
| Notes | 1.68 M, $1.82, 21 min | 1.61 M, $1.66, 19 min |
| Weather | 1.33 M, $1.50, 15 min | 1.20 M, $1.43, 16 min |
| Expenses | 1.53 M, $1.97, 20 min | 1.54 M, $1.80, 23 min |
| Bookmarks | 1.63 M, $1.93, 25 min | 1.91 M, $2.22, 25 min |
| Flashcards | 1.26 M, $1.65, 24 min | 1.54 M, $1.93, 21 min |

**The changes made in between show no effect on these applications**: three cost 5 to 9 % less, two cost 15 and 17 % more. That is how
much the median of five runs moves by itself, which is why the first table has the ten runs.

How far to trust it:

- With so few runs, the ranges overlap. The gaps in time of Bookmarks (5 %), and in tokens of Weather (1 %), are within the noise.
- JeKa, its plugin and its guide were improved with these applications in view. Only the first campaigns of Bookmarks and Flashcards
  were blind.
- The two tools didn't run at the same time: JeKa ran up to five runs at once, on separate machines, and Gradle at most two.
- In Expenses, only the Gradle agents wrote device tests, which takes time.
- **A first campaign of Weather had 3 successes out of 5** (`all-weather-opus-5.6-medium`): the incremental compilation of Kotlin, one
  day old, failed in a copy of a project, where the benchmark runs the tests again. It was a bug of JeKa, fixed by
  [jeka#756](https://github.com/jeka-dev/jeka/pull/756). The tables have the campaign run after the fix, `all-weather-opus-5.6-medium-2`.

The campaigns before that, from the last to the first, with JeKa improved between them:

| Campaign | Tokens, JeKa / Gradle | Cost, JeKa / Gradle | Time, JeKa / Gradle | Successful runs, JeKa / Gradle | |
|---|---:|---:|---:|---:|---|
| `flashcards-opus-5.6-medium` | 1.31 M / 1.91 M | $1.70 / $2.09 | 24 min / 26 min | 5/5, 5/5 | **the second confirmation**: written after JeKa was frozen, with faster builds |
| `bookmarks-opus-5.6-medium` | 1.85 M / 2.18 M | $2.28 / $2.45 | 30 min / 26 min | 5/5, 5/5 | **the first confirmation**: written after JeKa was frozen, same tests asked of both |
| `expenses-opus-5.6-medium` | 1.72 M / 2.54 M | $1.97 / $2.49 | 21 min / 38 min | 5/5, 5/5 | JeKa unchanged for it, but only the Gradle agents wrote tests on an emulator |
| `weather-opus-5.6-medium-2` | 1.32 M / 1.34 M | $1.56 / $1.60 | 18 min / 20 min | 4/5, 5/5 | JeKa was improved with this scenario |
| `notes-opus-5.6-medium-3` | 1.70 M / 2.22 M | $1.85 / $2.21 | 23 min / 27 min | 5/5, 5/5 | JeKa was improved with this scenario |

In the second confirmation, JeKa uses 31 % fewer tokens: 1.11 to 1.86 M, against 1.34 to 2.49 M with Gradle. The ranges overlap a
little, and five runs per tool are few. Its median time is 7 % shorter, which proves nothing: 19 to 37 min, against 21 to 32 min, and
the slowest run is a JeKa one. In the first confirmation, the gaps were 15 % fewer tokens, and 16 % more time. The older campaigns, which led to the improvements, are in `results` too:

| Campaign | Median tokens, JeKa / Gradle | |
|---|---:|---|
| `android-opus-5.6-medium` | 3.1 M / 1.9 M | notes, before `jeka android: guide` |
| `android-opus-5.6-medium-guide` | 1.2 M / 1.9 M | notes, with the first guide |
| `weather-opus-5.6-medium` | 2.4 M / 1.5 M | weather, which the guide didn't cover |
| `weather-jeka-2` | 1.1 M / not run | weather, three runs of JeKa alone, two successful |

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

### Expenses

`--scenario expenses`. Written before its first run, while JeKa and its guide were being fixed for the weather one. Nothing in them
was changed for it before that run.

| Step | What it exercises |
|---|---|
| [Create](scenario-expenses/1-create.md) an application to track expenses | Compose, storage at the choice of the agent |
| [Split](scenario-expenses/2-split.md) | a shared library module, and a second application |
| [French](scenario-expenses/3-french.md) | translated resources, in several modules |
| [Budget](scenario-expenses/4-budget.md) | notification and its permission, checked on an emulator |

### Bookmarks

`--scenario bookmarks`, the confirmation. JeKa and its plugin were frozen in `config.json` by commit `25b87e0e`, before this scenario
was written, and are not changed until its campaign is over.

In the expenses campaign, the five Gradle agents wrote tests of the screens on an emulator, and no JeKa one did: part of the gap came
from that. Here the prompts say which tests to provide, on the JVM and on an emulator, and the acceptance test counts those on an
emulator.

| Step | What it exercises |
|---|---|
| [Create](scenario-bookmarks/1-create.md) an application to keep bookmarks | Compose, storage, text shared by another application, instrumented tests |
| [Search](scenario-bookmarks/2-search.md) | search and favorites, data kept by the update |
| [Links](scenario-bookmarks/3-links.md) | deep link, an address saved once |
| [Reports](scenario-bookmarks/4-reports.md) | three bug reports: rotation, share while open, undo |

### Flashcards

`--scenario flashcards`, the second confirmation. Between the two, JeKa stopped compiling Kotlin again when nothing changed
([jeka#752](https://github.com/jeka-dev/jeka/pull/752)), loaded the compiler once per build
([jeka#753](https://github.com/jeka-dev/jeka/pull/753)), and its plugin prepared the libraries in parallel
([android-plugin#54](https://github.com/jeka-dev/android-plugin/pull/54)). Both were frozen in `config.json` by commit `f0684c63`,
before this scenario was written.

| Step | What it exercises |
|---|---|
| [Create](scenario-flashcards/1-create.md) an application to learn with flashcards | Compose, storage, instrumented tests |
| [Review](scenario-flashcards/2-review.md) | a second screen, data kept by the update |
| [Import](scenario-flashcards/3-import.md) | text shared by another application |
| [Reports](scenario-flashcards/4-reports.md) | three bug reports, which may not be real: rotation, share while open, import done twice |

## Build times of a large application

The applications of the scenarios have a few Kotlin files. [`large_app.py`](large_app.py) generates one of 400 files (13,500 lines, one
module, Compose, 33 test classes), and [`build_times.py`](build_times.py) times its builds, tests and APK, with both tools on the same
machine (4 cores), without any agent. Median of 3 builds, in seconds, on 30 December 2026:

| Change since the last build | JeKa | JeKa, not incremental | Gradle | Gradle, daemon stopped |
|---|---:|---:|---:|---:|
| First build, downloads included | 113.6 |  | 119.9 |  |
| Clean build | 43.0 | 41.9 | 30.0 |  |
| Nothing changed | 1.8 | 1.8 | 1.2 |  |
| Body of a function | 11.0 | 34.9 | 3.5 | 19.9 |
| A screen | 11.4 | 35.3 | 3.5 |  |
| Field added to a class, used by a few files | 13.5 | 35.8 | 4.1 |  |
| Field added to a class, used everywhere | 42.1 | 39.5 | 15.0 |  |
| A unit test | 6.9 | 7.9 | 2.0 |  |
| Compilation error | 3.7 | 14.5 | 1.2 |  |
| Error corrected | 3.4 | 29.8 | 1.0 |  |

- **Gradle is faster at every build after the first one**: its daemon stays in memory, with a warm compiler. JeKa has none, on purpose.
  When the daemon of Gradle is stopped, as in a CI, JeKa is faster after a change in one file.
- Gradle has its configuration cache, its build cache and its parallel mode on. JeKa has its default settings.
- "Not incremental" is JeKa before [jeka#754](https://github.com/jeka-dev/jeka/pull/754). The classes of its incremental builds are
  those of a clean build.
- This measure found that JeKa failed to build an application of this size, short of room for compiled code
  ([jeka#755](https://github.com/jeka-dev/jeka/pull/755)). It is fixed in the version measured here.
- The debug builds of JeKa dex only the classes that changed ([android-plugin#55](https://github.com/jeka-dev/android-plugin/pull/55)):
  in both columns, 4 s less after a change in one file.
- The code is generated: more regular than a real application.

### The same application in Kotlin and in Java

[`views_app.py`](views_app.py) generates another application twice, in Kotlin and in Java: 400 source files each, with the same packages,
classes and members, and XML layouts, as Java has no Compose. 15,100 lines in Kotlin, 30,000 in Java. All the builds ran on the same
machine, on 31 December 2026, with the settings above:

| Change since the last build | Kotlin: JeKa | Kotlin: Gradle | Kotlin: Gradle, daemon stopped | Java: JeKa | Java: JeKa, incremental | Java: Gradle | Java: Gradle, daemon stopped |
|---|---:|---:|---:|---:|---:|---:|---:|
| First build, downloads included | 66.6 | 65.0 |  | 36.2 |  | 39.8 |  |
| Clean build | 28.9 | 18.8 |  | 7.5 | 7.3 | 8.2 |  |
| Nothing changed | 1.1 | 0.9 |  | 1.2 | 1.1 | 0.9 |  |
| Body of a function | 8.1 | 2.5 | 15.4 | 5.5 | 3.6 | 2.1 | 9.9 |
| A screen | 8.7 | 2.4 |  | 5.4 | 3.6 | 2.0 |  |
| Field added to a class, used by a few files | 8.0 | 2.3 |  | 5.2 | 5.3 | 2.8 |  |
| Field added to a class, used everywhere | 7.9 | 2.2 |  | 5.2 | 5.3 | 2.9 |  |
| A unit test | 5.2 | 1.6 |  | 1.7 | 1.7 | 1.4 |  |
| Compilation error | 2.9 | 1.0 |  | 2.6 | 2.7 | 0.9 |  |
| Error corrected | 2.6 | 0.9 |  | 3.1 | 3.3 | 0.8 |  |

- **In Java, JeKa is faster than Gradle on a first build and on a clean one**, and takes about 3 s more after a change, or 1.5 s with
  its incremental compilation.
- "JeKa, incremental" is with `-D@project.compilation.incremental=true`: experimental, and off by default. A change in the body of a
  method, or in a screen, takes 3.6 s instead of 5.5 s. A field added with its accessors gains nothing: the classes using the changed
  one are compiled again, then those using them ([jeka#760](https://github.com/jeka-dev/jeka/issues/760) is about stopping earlier).
- The classes of the incremental builds were the same as those of a clean build.
- The fields are added in the body of the classes, with their accessors: the classes which use them don't need to be compiled again. In
  the Compose application above, they are added to the constructor of data classes, which does affect the others.
- Don't compare these times with those of the Compose application: it was measured on another machine.

## An existing application: AntennaPod

The five applications above start from nothing. In `--scenario antennapod`, the agent works on
[AntennaPod](https://github.com/AntennaPod/AntennaPod), a real podcast player of 36 modules and more than 600 Java files. It makes five
changes that its authors made in December 2026, in the same session ([prompts](scenario-antennapod)):

| Step | Change of the authors | Checked with |
|---|---|---|
| 1 | Dates with old time zones ([#9031](https://github.com/AntennaPod/AntennaPod/pull/9031)) | 18 tests |
| 2 | OkHttp 4.12 to 5.4 ([#8992](https://github.com/AntennaPod/AntennaPod/pull/8992)) | all the tests, the version in the APK |
| 3 | Sleep timer listening to the accelerometer ([#9003](https://github.com/AntennaPod/AntennaPod/pull/9003)) | 5 tests |
| 4 | Automatic download in the order of the queue ([#9091](https://github.com/AntennaPod/AntennaPod/pull/9091)) | 3 tests |
| 5 | Links to an episode ([#8978](https://github.com/AntennaPod/AntennaPod/pull/8978)) | all the tests, 51 of them for this change |

- **Same code**: with Gradle, the build of the authors, at the commit before these changes. With JeKa, its
  [port](https://github.com/jeka-dev/port-AntennaPod). The check compares the two trees: only the build files differ. The Wear OS
  application, which the port doesn't have, is left out of both.
- **Hidden tests**: after each step, the project is built in a new container with the unit tests of the authors, which the agent doesn't
  see. GitHub, where the solutions are, is out of the closed network.
- **A machine in use**: unlike above, the SDK, the JDK and the dependencies are there, and the project was just built and tested, with
  both tools. No process is left running: the first Gradle build starts its daemon.
- **Same instructions**: a `CLAUDE.md` with the same rules, and the commands of each build tool.
- JeKa runs all the tests of a module in one JVM, its default. The Gradle build of the authors starts one per test class.
- The [check](../.github/workflows/android-check.yml), without any agent, verifies with both tools that the tests of the authors fail
  before each change, and pass after it.

### Results on AntennaPod

**JeKa costs about 10 % more than Gradle, and takes less time**, after the improvements that the first campaign led to:

| | JeKa, first campaign | JeKa, after the improvements | Gradle |
|---|---:|---:|---:|
| Cost | $4.23 (4.10 – 4.67) | $3.74 (3.66 – 3.88) | **$3.41** (3.03 – 4.31) |
| Tokens | 5.2 M | 4.1 M | **3.3 M** |
| Time, end to end | 16.6 min | **14.1 min** | 17.1 min |
| of which build commands | 9.8 min | 6.9 min | 11.0 min |
| Builds | 21 | 12 | 12 |
| Successful runs | 5/5 | 4/5 | 5/5 |

- **What changed**, in the campaign [2027-01-01-antennapod-doc](results/2027-01-01-antennapod-doc/report.md): JeKa documents how it chooses
  between the variants of a Kotlin Multiplatform library, and shows them in its dependency tree
  ([jeka#781](https://github.com/jeka-dev/jeka/pull/781)), the guide of the plugin says it too, the plugin doesn't compile the unchanged
  tests again ([android-plugin#59](https://github.com/jeka-dev/android-plugin/pull/59)), and the bug below is fixed.
- **These improvements were made with this scenario in view**, and measured on it again: the gap may be wider on another application.
- **The failed run of JeKa is one for the rule, not for the code.** The agent made a test fail on purpose, to prove that it finds the bug,
  then ran the final tests in a copy: the red report stayed in the project. All the hidden tests pass. The rule was set before the runs, so
  the run counts as failed. The medians are those of the four others; this one cost $3.55, in 16.0 min.

The first campaign, [2027-01-01-antennapod](results/2027-01-01-antennapod/report.md), had 5 runs per tool, all successful. Gradle wasn't run
again since.

- **JeKa cost 24 % more than Gradle**, for the same time.
- **A bug of the Android plugin hit 4 JeKa runs out of 5.** When the agent built a copy of the project at the same time, as to compare with
  and without its fix, a module went missing from the classpath, and the next builds kept failing until the agent found the cached file to
  delete. Fixed since in [android-plugin#57](https://github.com/jeka-dev/android-plugin/pull/57): these runs don't have the fix.
- **The bug isn't the reason of the gap.** With the fix, no run met it again, and the cost is the same: $4.21 (3.80 – 4.31), 5.3 M tokens,
  16.2 min, median of 3 runs ([campaign](results/2027-01-01-antennapod-aar-fix/report.md)). The fourth one never started its agent: the
  preparation of its machine was blocked, because Maven Central asked to wait 18,281 seconds, five hours, and JeKa did so without a word.
  It now waits two minutes at most, and says why ([jeka#780](https://github.com/jeka-dev/jeka/pull/780)).
- **The agents looked for answers in the documentation of JeKa.** To upgrade OkHttp, they read it several times to know how JeKa chooses
  between the Android and the JVM artifacts of a library, and one unzipped the sources of the plugin. With Gradle, they know. What they
  read stays in the context, and is paid again at each of the following turns. They also make more turns: 55 to 60, instead of 40.
- One Gradle run was started again: Maven Central refused a download (HTTP 429) while its machine was prepared, before the agent.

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
  named `0.12.5` and `0.12.5-0` in the images, before their release (`0.12.6` in the first campaigns). JeKa 0.12.5 was released on the
  evening of 1 January 2027: it is the commit measured that day, plus new names for some options. A campaign measures the version of its
  time: don't mix them.
  - Before the pilot: DataStore 1.1.7 failed in D8 ([jeka#742](https://github.com/jeka-dev/jeka/pull/742)).
  - After the pilot: short Kotlin errors ([jeka#743](https://github.com/jeka-dev/jeka/pull/743)).
  - After `android-opus-5.6-medium`: DataStore 1.2.1 failed too, for 3 agents out of 5, and less noise in the output
    ([jeka#746](https://github.com/jeka-dev/jeka/pull/746)); `jeka android: guide`, one page that replaces the README the agents
    read ([android-plugin#50](https://github.com/jeka-dev/android-plugin/pull/50)). The example of this guide is an app with Compose
    and Room, as the one of the first step: a usual pair, but it does help here. It doesn't name DataStore.
- **Device commands** (`jeka android: run`, `adb`, `emulator`...) are not counted as builds, with either tool.
  - After `android-opus-5.6-medium-guide`: two JeKa commands run at once on the first use failed, for 5 agents out of 5 (jeka#746 too).
  - After `weather-opus-5.6-medium`: default value of a property ([jeka#748](https://github.com/jeka-dev/jeka/pull/748)), all the
    flavors in one command, network of the emulator, flavors and release in the guide
    ([android-plugin#51](https://github.com/jeka-dev/android-plugin/pull/51)).
- **Lint**: a release build with Gradle runs the fatal checks of Android Lint, a release build with JeKa doesn't (`jeka android: lint`
  does). Gradle does more there, which costs time, and may find mistakes. It matters in the weather scenario.
- **The preparation of the machines uses a cache**, for Maven Central not to refuse its downloads: the dependencies of the build of JeKa, and
  those of AntennaPod, which are on the machine in any case ([downloads.py](downloads.py)). The downloads of the agents are never cached.
- **Outages are not counted**: when a step fails while a repository refused the downloads of the machine (HTTP 429), or when the
  emulator of the acceptance test fails twice, or its Android system crashes, the run is dropped, listed in the report with its reason, and has to be run again.
- **Corrected afterwards**: in `weather-opus-5.6-medium`, the acceptance test demanded version 1.1.0 after the bug reports, though
  the prompt names none: the ten agents delivered 1.1.1, and failed. The results were computed again from the checks that had been
  recorded. The three runs that still fail (two with JeKa, one with Gradle) do so on the first launch after the boot only, "No
  connection": probably the emulator of the test, whose network was not waited for. It is since then.
- **Corrected afterwards too**: in `flashcards-opus-5.6-medium`, the acceptance test demanded 8 instrumented tests at the last step, and
  three Gradle runs had 7. The prompt asks for a test per report, and in these runs the one of the text shared while the application is
  open was there since the step before: the agents checked that it catches the bug. 7 are now enough, with both tools, and these three
  runs are successes. Without this, Gradle would have 2 successes out of 5.
- **A run lost by the emulator**: in the same campaign, the first JeKa run was dropped at the second step, "the screen could not be read".
  Replayed, its application passes 2 times out of 2. It was run again, after the nine others.
- **Runs lost by the test itself**: in `expenses-opus-5.6-medium`, three Gradle runs were dropped at the last step, "the screen could not
  be read", and no JeKa one. The test started the application too soon after clearing its data. Replayed, the application of a JeKa
  run failed the same way, and with the fix the applications of two of these Gradle runs and of a JeKa one pass 5 times out of 5. The
  three Gradle runs were run again.
- **No background tasks**: from `expenses-opus-5.6-medium` on, the agent can't leave a command in the background (`&` still works). In
  `weather-jeka-2`, an agent did it with the last build, and ended its turn: nobody wakes it up in this mode, and the APKs were the
  old ones. The same for both tools.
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
