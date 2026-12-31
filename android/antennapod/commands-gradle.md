| Debug app | `./gradlew :app:assembleFreeDebug` |
| Unit tests of a module | `./gradlew :playback:service:testFreeDebugUnitTest`, or `:model:testDebugUnitTest` for a module without flavors |
| One test class | `./gradlew :playback:service:testFreeDebugUnitTest --tests '*ClockSleepTimerTest'` |
| All the unit tests | `./gradlew testFreeDebugUnitTest testDebugUnitTest` |
| Documentation of the build tool | `./gradlew help --task <task>`, and `./gradlew :app:tasks` |
