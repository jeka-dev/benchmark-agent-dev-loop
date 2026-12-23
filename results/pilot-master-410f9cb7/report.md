# Campaign pilot-master-410f9cb7

- Model: `claude-opus-5-6`, effort `high`; Claude Code 2.1.355
- Tools: JeKa master-SNAPSHOT (snapshot of commit 410f9cb7), Maven 3.9.16, Gradle 9.9.4; Java 21
- Runs from 2026-12-23T15:15:59+00:00 to 2026-12-23T15:18:07+00:00
- Limit per run: 45 min, 8,000,000 tokens

One run is one session: 1-create, then 2-csv, then 3-rules, then 4-mapstruct, then 5-concurrency, then 6-custom-build. 
Median (min – max) over the **successful** runs. A run succeeds when, after every step, the agent's tests pass and the external acceptance test passes, within the limit. Read the success rate first: a tool with failed runs is measured on its easiest ones.

## Web closed

| | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| Successful runs | 1 / 1 | 0 / 0 | 0 / 0 |
| Stopped by the limit | 0 | 0 | 0 |
| Total tokens | 2,490,291 (2,490,291 – 2,490,291) | n/a | n/a |
| Input tokens, not cached | 72 (72 – 72) | n/a | n/a |
| Cache write tokens | 109,066 (109,066 – 109,066) | n/a | n/a |
| Cache read tokens | 2,331,990 (2,331,990 – 2,331,990) | n/a | n/a |
| Output tokens, thinking included | 49,163 (49,163 – 49,163) | n/a | n/a |
| Thinking tokens | 9,870 (9,870 – 9,870) | n/a | n/a |
| Time, end to end (s) | 587 (587 – 587) | n/a | n/a |
| of which build commands (s) | 102 (102 – 102) | n/a | n/a |
| of which downloading (s) | 42 (42 – 42) | n/a | n/a |
| Cost at API prices (USD) | 2.32 (2.32 – 2.32) | n/a | n/a |
| Turns | 35 (35 – 35) | n/a | n/a |
| Tool calls | 29 (29 – 29) | n/a | n/a |
| Builds | 7 (7 – 7) | n/a | n/a |
| Failed builds | 1 (1 – 1) | n/a | n/a |
| Read from build output (tokens, estimate) | 9,857 (9,857 – 9,857) | n/a | n/a |
| Read from tool help (tokens, estimate) | 3,642 (3,642 – 3,642) | n/a | n/a |
| Read from the web (tokens, estimate) | 5,024 (5,024 – 5,024) | n/a | n/a |

Cumulated after each step: does the learning cost of a tool pay off along the way?

| After step | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| 1-create | $0.68, 433,415 tokens, 127 s | n/a | n/a |
| 2-csv | $1.11, 882,340 tokens, 223 s | n/a | n/a |
| 3-rules | $1.50, 1,158,401 tokens, 328 s | n/a | n/a |
| 4-mapstruct | $1.71, 1,558,152 tokens, 374 s | n/a | n/a |
| 5-concurrency | $1.95, 1,886,063 tokens, 511 s | n/a | n/a |
| 6-custom-build | $2.32, 2,490,291 tokens, 587 s | n/a | n/a |

Each step alone:

| Step | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| 1-create | $0.68, 433,415 tokens, 127 s, 3 builds, 0 failed | n/a | n/a |
| 2-csv | $0.43, 448,925 tokens, 96 s, 0 builds, 0 failed | n/a | n/a |
| 3-rules | $0.38, 276,061 tokens, 104 s, 1 builds, 1 failed | n/a | n/a |
| 4-mapstruct | $0.21, 399,751 tokens, 47 s, 0 builds, 0 failed | n/a | n/a |
| 5-concurrency | $0.24, 327,911 tokens, 136 s, 1 builds, 0 failed | n/a | n/a |
| 6-custom-build | $0.37, 604,228 tokens, 76 s, 2 builds, 0 failed | n/a | n/a |

Runs to check by hand: a shell command names an outside URL, on a host that builds need:

- jeka run 1: `ls -la /work ~ ~/.jeka 2>&1; which jeka java mvn gradle jbang; java -version 2>&1; env | grep -i -E 'java|jeka|proxy|maven'; curl -sI -m 10 https://repo1.maven.org/maven2/dev/jeka/jeka-core/maven-metadata.xml | head -3; curl -s -m 10 https://repo1.maven.org/maven2/dev/jeka/jeka-core/maven-metadata.x`

## Web open

| | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| Successful runs | 1 / 1 | 0 / 0 | 0 / 0 |
| Stopped by the limit | 0 | 0 | 0 |
| Total tokens | 2,555,892 (2,555,892 – 2,555,892) | n/a | n/a |
| Input tokens, not cached | 74 (74 – 74) | n/a | n/a |
| Cache write tokens | 109,109 (109,109 – 109,109) | n/a | n/a |
| Cache read tokens | 2,389,546 (2,389,546 – 2,389,546) | n/a | n/a |
| Output tokens, thinking included | 57,163 (57,163 – 57,163) | n/a | n/a |
| Thinking tokens | 12,391 (12,391 – 12,391) | n/a | n/a |
| Time, end to end (s) | 697 (697 – 697) | n/a | n/a |
| of which build commands (s) | 193 (193 – 193) | n/a | n/a |
| of which downloading (s) | 48 (48 – 48) | n/a | n/a |
| Cost at API prices (USD) | 2.49 (2.49 – 2.49) | n/a | n/a |
| Turns | 36 (36 – 36) | n/a | n/a |
| Tool calls | 30 (30 – 30) | n/a | n/a |
| Builds | 12 (12 – 12) | n/a | n/a |
| Failed builds | 1 (1 – 1) | n/a | n/a |
| Read from build output (tokens, estimate) | 12,772 (12,772 – 12,772) | n/a | n/a |
| Read from tool help (tokens, estimate) | 2,567 (2,567 – 2,567) | n/a | n/a |
| Read from the web (tokens, estimate) | 3,390 (3,390 – 3,390) | n/a | n/a |

Cumulated after each step: does the learning cost of a tool pay off along the way?

| After step | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| 1-create | $0.60, 347,175 tokens, 154 s | n/a | n/a |
| 2-csv | $1.01, 686,748 tokens, 253 s | n/a | n/a |
| 3-rules | $1.51, 1,205,352 tokens, 370 s | n/a | n/a |
| 4-mapstruct | $1.82, 1,607,331 tokens, 445 s | n/a | n/a |
| 5-concurrency | $2.15, 2,055,127 tokens, 608 s | n/a | n/a |
| 6-custom-build | $2.49, 2,555,892 tokens, 697 s | n/a | n/a |

Each step alone:

| Step | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| 1-create | $0.60, 347,175 tokens, 154 s, 3 builds, 0 failed | n/a | n/a |
| 2-csv | $0.41, 339,573 tokens, 99 s, 2 builds, 1 failed | n/a | n/a |
| 3-rules | $0.50, 518,604 tokens, 117 s, 1 builds, 0 failed | n/a | n/a |
| 4-mapstruct | $0.32, 401,979 tokens, 75 s, 1 builds, 0 failed | n/a | n/a |
| 5-concurrency | $0.32, 447,796 tokens, 163 s, 2 builds, 0 failed | n/a | n/a |
| 6-custom-build | $0.35, 500,765 tokens, 89 s, 3 builds, 0 failed | n/a | n/a |
