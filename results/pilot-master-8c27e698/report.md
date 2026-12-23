# Campaign pilot-master-8c27e698

- Model: `claude-opus-5-6`, effort `high`; Claude Code 2.1.355
- Tools: JeKa master-SNAPSHOT (snapshot of commit 8c27e698), Maven 3.9.16, Gradle 9.9.4; Java 21
- Runs from 2026-12-23T13:57:21+00:00 to 2026-12-23T13:57:37+00:00
- Limit per run: 45 min, 8,000,000 tokens

One run is one session: 1-create, then 2-csv, then 3-rules, then 4-mapstruct, then 5-concurrency, then 6-custom-build. 
Median (min – max) over the **successful** runs. A run succeeds when, after every step, the agent's tests pass and the external acceptance test passes, within the limit. Read the success rate first: a tool with failed runs is measured on its easiest ones.

## Web closed

| | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| Successful runs | 1 / 1 | 0 / 0 | 0 / 0 |
| Stopped by the limit | 0 | 0 | 0 |
| Total tokens | 2,239,830 (2,239,830 – 2,239,830) | n/a | n/a |
| Input tokens, not cached | 66 (66 – 66) | n/a | n/a |
| Cache write tokens | 111,152 (111,152 – 111,152) | n/a | n/a |
| Cache read tokens | 2,076,118 (2,076,118 – 2,076,118) | n/a | n/a |
| Output tokens, thinking included | 52,494 (52,494 – 52,494) | n/a | n/a |
| Thinking tokens | 10,398 (10,398 – 10,398) | n/a | n/a |
| Time, end to end (s) | 689 (689 – 689) | n/a | n/a |
| of which build commands (s) | 251 (251 – 251) | n/a | n/a |
| of which downloading (s) | 43 (43 – 43) | n/a | n/a |
| Cost at API prices (USD) | 2.35 (2.35 – 2.35) | n/a | n/a |
| Turns | 37 (37 – 37) | n/a | n/a |
| Tool calls | 31 (31 – 31) | n/a | n/a |
| Builds | 15 (15 – 15) | n/a | n/a |
| Failed builds | 0 (0 – 0) | n/a | n/a |
| Read from build output (tokens, estimate) | 21,507 (21,507 – 21,507) | n/a | n/a |
| Read from tool help (tokens, estimate) | 2,255 (2,255 – 2,255) | n/a | n/a |
| Read from the web (tokens, estimate) | 766 (766 – 766) | n/a | n/a |

Cumulated after each step: does the learning cost of a tool pay off along the way?

| After step | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| 1-create | $0.49, 246,270 tokens, 126 s | n/a | n/a |
| 2-csv | $0.91, 560,122 tokens, 249 s | n/a | n/a |
| 3-rules | $1.29, 803,476 tokens, 347 s | n/a | n/a |
| 4-mapstruct | $1.58, 1,176,998 tokens, 416 s | n/a | n/a |
| 5-concurrency | $1.86, 1,495,975 tokens, 587 s | n/a | n/a |
| 6-custom-build | $2.35, 2,239,830 tokens, 689 s | n/a | n/a |

Each step alone:

| Step | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| 1-create | $0.49, 246,270 tokens, 126 s, 4 builds, 0 failed | n/a | n/a |
| 2-csv | $0.42, 313,852 tokens, 123 s, 3 builds, 0 failed | n/a | n/a |
| 3-rules | $0.37, 243,354 tokens, 98 s, 1 builds, 0 failed | n/a | n/a |
| 4-mapstruct | $0.29, 373,522 tokens, 69 s, 2 builds, 0 failed | n/a | n/a |
| 5-concurrency | $0.28, 318,977 tokens, 171 s, 2 builds, 0 failed | n/a | n/a |
| 6-custom-build | $0.49, 743,855 tokens, 103 s, 3 builds, 0 failed | n/a | n/a |

Runs to check by hand: a shell command names an outside URL, on a host that builds need:

- jeka run 1: `cd /work; ls -la; java -version 2>&1; which jeka mvn gradle; ls -la ~ ~/.jeka ~/.m2 2>&1 | head -40; env | grep -i -E 'proxy|jeka|java'; curl -sI https://repo1.maven.org/maven2/dev/jeka/jeka-core/maven-metadata.xml | head -3; curl -s https://repo1.maven.org/maven2/dev/jeka/jeka-core/maven-metadata.x`

## Web open

| | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| Successful runs | 1 / 1 | 0 / 0 | 0 / 0 |
| Stopped by the limit | 0 | 0 | 0 |
| Total tokens | 2,222,017 (2,222,017 – 2,222,017) | n/a | n/a |
| Input tokens, not cached | 66 (66 – 66) | n/a | n/a |
| Cache write tokens | 113,034 (113,034 – 113,034) | n/a | n/a |
| Cache read tokens | 2,057,930 (2,057,930 – 2,057,930) | n/a | n/a |
| Output tokens, thinking included | 50,987 (50,987 – 50,987) | n/a | n/a |
| Thinking tokens | 11,706 (11,706 – 11,706) | n/a | n/a |
| Time, end to end (s) | 688 (688 – 688) | n/a | n/a |
| of which build commands (s) | 191 (191 – 191) | n/a | n/a |
| of which downloading (s) | 36 (36 – 36) | n/a | n/a |
| Cost at API prices (USD) | 2.34 (2.34 – 2.34) | n/a | n/a |
| Turns | 33 (33 – 33) | n/a | n/a |
| Tool calls | 27 (27 – 27) | n/a | n/a |
| Builds | 8 (8 – 8) | n/a | n/a |
| Failed builds | 1 (1 – 1) | n/a | n/a |
| Read from build output (tokens, estimate) | 9,900 (9,900 – 9,900) | n/a | n/a |
| Read from tool help (tokens, estimate) | 1,832 (1,832 – 1,832) | n/a | n/a |
| Read from the web (tokens, estimate) | 1,777 (1,777 – 1,777) | n/a | n/a |

Cumulated after each step: does the learning cost of a tool pay off along the way?

| After step | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| 1-create | $0.56, 285,791 tokens, 131 s | n/a | n/a |
| 2-csv | $0.94, 538,708 tokens, 241 s | n/a | n/a |
| 3-rules | $1.31, 702,925 tokens, 338 s | n/a | n/a |
| 4-mapstruct | $1.53, 977,678 tokens, 396 s | n/a | n/a |
| 5-concurrency | $1.84, 1,492,221 tokens, 590 s | n/a | n/a |
| 6-custom-build | $2.34, 2,222,017 tokens, 688 s | n/a | n/a |

Each step alone:

| Step | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| 1-create | $0.56, 285,791 tokens, 131 s, 2 builds, 0 failed | n/a | n/a |
| 2-csv | $0.38, 252,917 tokens, 110 s, 2 builds, 1 failed | n/a | n/a |
| 3-rules | $0.36, 164,217 tokens, 97 s, 1 builds, 0 failed | n/a | n/a |
| 4-mapstruct | $0.22, 274,753 tokens, 58 s, 1 builds, 0 failed | n/a | n/a |
| 5-concurrency | $0.31, 514,543 tokens, 194 s, 1 builds, 0 failed | n/a | n/a |
| 6-custom-build | $0.50, 729,796 tokens, 98 s, 1 builds, 0 failed | n/a | n/a |
