Median time of a build, in seconds: the same application of 400 source files in Kotlin and in Java, tests and APK. 3 builds per line.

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
