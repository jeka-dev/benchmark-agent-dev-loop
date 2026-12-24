# Build times of the projects of campaign master-c512ab82-8steps

Seconds, measured on one machine without any agent, dependencies already downloaded: median of the runs, each being the median of 3 builds. The number of tests is that of the agent: compare the builds with tests with care. Gradle keeps its daemon between builds, except on the first line.

## Before the custom build steps

| Build | JeKa |
|---|---:|
| Clean build with tests, no daemon | 17.9 |
| Clean build with tests | 17.9 |
| Clean build, jar only | 2.4 |
| One class added, jar only | 2.4 |
| Nothing changed, jar only | 0.8 |
| Nothing changed, with tests | 0.9 |
| Tests in the project | 49 |

## At the end, with the three custom tasks

| Build | JeKa |
|---|---:|
| Clean build with tests, no daemon | 19.1 |
| Clean build with tests | 19.1 |
| Clean build, jar only | 3.8 |
| One class added, jar only | 3.9 |
| Nothing changed, jar only | 3.9 |
| Nothing changed, with tests | 3.9 |
| Tests in the project | 54 |
