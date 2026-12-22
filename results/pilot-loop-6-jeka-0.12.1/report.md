# Campaign pilot-loop-6-jeka-0.12.1

- Model: `claude-opus-5-6`, effort `high`; Claude Code 2.1.355
- Tools: JeKa 0.12.1 (built from commit 3038a024), Maven 3.9.16, Gradle 9.9.4; Java 21
- Runs from 2026-12-22T14:18:38+00:00 to 2026-12-22T14:20:25+00:00
- Limit per run: 45 min, 8,000,000 tokens

One run is one session: 1-create, then 2-csv, then 3-rules, then 4-mapstruct, then 5-concurrency, then 6-custom-build. 
Median (min – max) over the **successful** runs. A run succeeds when, after every step, the agent's tests pass and the external acceptance test passes, within the limit. Read the success rate first: a tool with failed runs is measured on its easiest ones.

## Web closed

| | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| Successful runs | 1 / 1 | 0 / 0 | 0 / 0 |
| Stopped by the limit | 0 | 0 | 0 |
| Total tokens | 2,856,258 (2,856,258 – 2,856,258) | n/a | n/a |
| Input tokens, not cached | 70 (70 – 70) | n/a | n/a |
| Cache write tokens | 139,832 (139,832 – 139,832) | n/a | n/a |
| Cache read tokens | 2,661,782 (2,661,782 – 2,661,782) | n/a | n/a |
| Output tokens, thinking included | 54,574 (54,574 – 54,574) | n/a | n/a |
| Thinking tokens | 11,578 (11,578 – 11,578) | n/a | n/a |
| Time, end to end (s) | 716 (716 – 716) | n/a | n/a |
| of which build commands (s) | 274 (274 – 274) | n/a | n/a |
| of which downloading (s) | 30 (30 – 30) | n/a | n/a |
| Cost at API prices (USD) | 2.74 (2.74 – 2.74) | n/a | n/a |
| Turns | 35 (35 – 35) | n/a | n/a |
| Tool calls | 29 (29 – 29) | n/a | n/a |
| Builds | 12 (12 – 12) | n/a | n/a |
| Failed builds | 0 (0 – 0) | n/a | n/a |
| Read from build output (tokens, estimate) | 17,264 (17,264 – 17,264) | n/a | n/a |
| Read from tool help (tokens, estimate) | 2,928 (2,928 – 2,928) | n/a | n/a |
| Read from the web (tokens, estimate) | 10,798 (10,798 – 10,798) | n/a | n/a |

Cumulated after each step: does the learning cost of a tool pay off along the way?

| After step | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| 1-create | $0.65, 355,128 tokens, 142 s | n/a | n/a |
| 2-csv | $1.07, 737,903 tokens, 262 s | n/a | n/a |
| 3-rules | $1.45, 1,017,498 tokens, 372 s | n/a | n/a |
| 4-mapstruct | $1.69, 1,326,593 tokens, 432 s | n/a | n/a |
| 5-concurrency | $1.99, 1,675,882 tokens, 590 s | n/a | n/a |
| 6-custom-build | $2.74, 2,856,258 tokens, 716 s | n/a | n/a |

Each step alone:

| Step | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| 1-create | $0.65, 355,128 tokens, 142 s, 4 builds, 0 failed | n/a | n/a |
| 2-csv | $0.42, 382,775 tokens, 120 s, 2 builds, 0 failed | n/a | n/a |
| 3-rules | $0.37, 279,595 tokens, 111 s, 1 builds, 0 failed | n/a | n/a |
| 4-mapstruct | $0.25, 309,095 tokens, 60 s, 1 builds, 0 failed | n/a | n/a |
| 5-concurrency | $0.30, 349,289 tokens, 158 s, 2 builds, 0 failed | n/a | n/a |
| 6-custom-build | $0.75, 1,180,376 tokens, 126 s, 2 builds, 0 failed | n/a | n/a |

Runs to check by hand: a shell command names an outside URL, on a host that builds need:

- jeka run 1: `ls -la /work; which java javac jeka mvn gradle curl unzip jbang; java -version 2>&1; echo "JH=$JAVA_HOME"; env | grep -i -E 'proxy|jeka'; ls -la ~ ~/.jeka ~/.m2 2>&1 | head -40; curl -sS -m 20 https://repo1.maven.org/maven2/dev/jeka/jeka-core/maven-metadata.xml | tail -30; curl -sS -m 20 https://rep`

## Web open

| | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| Successful runs | 0 / 1 | 0 / 0 | 0 / 0 |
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

Failed runs:

- jeka run 1, step 3-rules: tests: 0 run, 0 failed
