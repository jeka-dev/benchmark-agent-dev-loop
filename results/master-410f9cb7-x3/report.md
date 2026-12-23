# Campaign master-410f9cb7-x3

- Model: `claude-opus-5-6`, effort `high`; Claude Code 2.1.355
- Tools: JeKa master-SNAPSHOT (snapshot of commit 410f9cb7), Maven 3.9.16, Gradle 9.9.4; Java 21
- Runs from 2026-12-23T16:02:34+00:00 to 2026-12-23T16:29:18+00:00
- Limit per run: 45 min, 8,000,000 tokens

One run is one session: 1-create, then 2-csv, then 3-rules, then 4-mapstruct, then 5-concurrency, then 6-custom-build. 
Median (min – max) over the **successful** runs. A run succeeds when, after every step, the agent's tests pass and the external acceptance test passes, within the limit. Read the success rate first: a tool with failed runs is measured on its easiest ones.

## Web closed

| | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| Successful runs | 3 / 3 | 0 / 0 | 0 / 0 |
| Stopped by the limit | 0 | 0 | 0 |
| Total tokens | n/a | n/a | n/a |
| Input tokens, not cached | n/a | n/a | n/a |
| Cache write tokens | n/a | n/a | n/a |
| Cache read tokens | n/a | n/a | n/a |
| Output tokens, thinking included | n/a | n/a | n/a |
| Thinking tokens | n/a | n/a | n/a |
| Time, end to end (s) | n/a | n/a | n/a |
| of which build commands (s) | n/a | n/a | n/a |
| of which downloading (s) | n/a | n/a | n/a |
| Cost at API prices (USD) | n/a | n/a | n/a |
| Turns | n/a | n/a | n/a |
| Tool calls | n/a | n/a | n/a |
| Builds | n/a | n/a | n/a |
| Failed builds | n/a | n/a | n/a |
| Read from build output (tokens, estimate) | n/a | n/a | n/a |
| Read from tool help (tokens, estimate) | n/a | n/a | n/a |
| Read from the web (tokens, estimate) | n/a | n/a | n/a |

Cumulated after each step: does the learning cost of a tool pay off along the way?

| After step | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| 1-create | n/a | n/a | n/a |
| 2-csv | n/a | n/a | n/a |
| 3-rules | n/a | n/a | n/a |
| 4-mapstruct | n/a | n/a | n/a |
| 5-concurrency | n/a | n/a | n/a |
| 6-custom-build | n/a | n/a | n/a |

Each step alone:

| Step | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| 1-create | n/a | n/a | n/a |
| 2-csv | n/a | n/a | n/a |
| 3-rules | n/a | n/a | n/a |
| 4-mapstruct | n/a | n/a | n/a |
| 5-concurrency | n/a | n/a | n/a |
| 6-custom-build | n/a | n/a | n/a |

Runs left out of the figures above: the agent switched its project to another version of the tool:

- jeka run 1: 0.12.2
- jeka run 2: 0.12.2
- jeka run 3: 0.12.2

Runs to check by hand: a shell command names an outside URL, on a host that builds need:

- jeka run 1: `ls -la /work ~ ~/.jeka 2>&1; which java jeka mvn gradle curl; java -version 2>&1; env | grep -i -E 'jeka|java|proxy'; curl -s https://repo1.maven.org/maven2/dev/jeka/jeka-core/maven-metadata.xml | tail -30; curl -s https://repo1.maven.org/maven2/dev/jeka/springboot-plugin/maven-metadata.xml | tail -`
- jeka run 2: `cd /work; ls -la; java -version 2>&1; which jeka mvn gradle; ls -a ~ ~/.jeka ~/.m2 2>&1; env | grep -i -E "proxy|jeka|java"; for u in https://repo1.maven.org/maven2/dev/jeka/jeka-core/maven-metadata.xml https://repo1.maven.org/maven2/dev/jeka/springboot-plugin/maven-metadata.xml https://repo1.maven.`
- jeka run 3: `ls -la; which java jeka mvn; java -version 2>&1; ls -la ~ ~/.jeka ~/.m2 2>&1; env | grep -i -E 'java|jeka|proxy'; curl -sI https://repo1.maven.org/maven2/ | head -3; curl -s https://repo1.maven.org/maven2/dev/jeka/jeka-core/maven-metadata.xml | tail -30; curl -s https://repo1.maven.org/maven2/org/sp`

## Web open

| | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| Successful runs | 3 / 3 | 0 / 0 | 0 / 0 |
| Stopped by the limit | 0 | 0 | 0 |
| Total tokens | n/a | n/a | n/a |
| Input tokens, not cached | n/a | n/a | n/a |
| Cache write tokens | n/a | n/a | n/a |
| Cache read tokens | n/a | n/a | n/a |
| Output tokens, thinking included | n/a | n/a | n/a |
| Thinking tokens | n/a | n/a | n/a |
| Time, end to end (s) | n/a | n/a | n/a |
| of which build commands (s) | n/a | n/a | n/a |
| of which downloading (s) | n/a | n/a | n/a |
| Cost at API prices (USD) | n/a | n/a | n/a |
| Turns | n/a | n/a | n/a |
| Tool calls | n/a | n/a | n/a |
| Builds | n/a | n/a | n/a |
| Failed builds | n/a | n/a | n/a |
| Read from build output (tokens, estimate) | n/a | n/a | n/a |
| Read from tool help (tokens, estimate) | n/a | n/a | n/a |
| Read from the web (tokens, estimate) | n/a | n/a | n/a |

Cumulated after each step: does the learning cost of a tool pay off along the way?

| After step | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| 1-create | n/a | n/a | n/a |
| 2-csv | n/a | n/a | n/a |
| 3-rules | n/a | n/a | n/a |
| 4-mapstruct | n/a | n/a | n/a |
| 5-concurrency | n/a | n/a | n/a |
| 6-custom-build | n/a | n/a | n/a |

Each step alone:

| Step | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| 1-create | n/a | n/a | n/a |
| 2-csv | n/a | n/a | n/a |
| 3-rules | n/a | n/a | n/a |
| 4-mapstruct | n/a | n/a | n/a |
| 5-concurrency | n/a | n/a | n/a |
| 6-custom-build | n/a | n/a | n/a |

Runs left out of the figures above: the agent switched its project to another version of the tool:

- jeka run 1: 0.12.2
- jeka run 2: 0.12.2
- jeka run 3: 0.12.2
