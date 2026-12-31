| Debug app | `cd app && jeka project: pack` |
| Unit tests of a module | `cd playback/service && jeka project: test` |
| One test class | `cd playback/service && jeka project: test test.includePatterns='.*ClockSleepTimerTest'` |
| All the unit tests | `jeka project: test`, in the root directory |
| Documentation of the build tool | `jeka --llms`, and `jeka android: --doc` for its Android plugin |
