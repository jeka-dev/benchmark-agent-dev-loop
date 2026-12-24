# Build times of the projects of campaign pilot-0.12.3-8steps

Seconds, measured on one machine without any agent, dependencies already downloaded: median of the runs, each being the median of 3 builds. The number of tests is that of the agent: compare the builds with tests with care. Gradle keeps its daemon between builds, except on the first line.

## Before the custom build steps

| Build | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| Clean build with tests, no daemon | 18.4 | 20.5 | 27.8 |
| Clean build with tests | 18.4 | 20.5 | 16.7 |
| Clean build, jar only | 2.3 | 8.2 | 2.8 |
| One class added, jar only | 2.3 | 8.0 | 2.0 |
| Nothing changed, jar only | 0.8 | 4.3 | 1.3 |
| Nothing changed, with tests | 0.9 | 16.5 | 1.4 |
| Tests in the project | 51 | 50 | 93 |

## At the end, with the three custom tasks

| Build | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| Clean build with tests, no daemon | 20.0 | 28.1 | 31.4 |
| Clean build with tests | 20.0 | 28.1 | 17.4 |
| Clean build, jar only | 3.9 | 15.0 | 3.0 |
| One class added, jar only | 3.7 | 14.2 | 2.1 |
| Nothing changed, jar only | 3.7 | 10.7 | 1.5 |
| Nothing changed, with tests | 3.7 | 24.2 | 1.5 |
| Tests in the project | 55 | 55 | 101 |
