# Campaign pilot-0.12.3-8steps

- Model: `claude-opus-5-6`, effort `high`; Claude Code 2.1.355
- Tools: JeKa 0.12.3, Maven 3.9.16, Gradle 9.9.4; Java 21
- Runs from 2026-12-23T22:34:53+00:00 to 2026-12-23T22:36:21+00:00
- Limit per run: 45 min, 8,000,000 tokens

One run is one session: 1-create, then 2-csv, then 3-rules, then 4-mapstruct, then 5-concurrency, then 6-custom-build, then 7-codegen, then 8-signature. 
Median (min – max) over the **successful** runs. A run succeeds when, after every step, the agent's tests pass and the external acceptance test passes, within the limit. Read the success rate first: a tool with failed runs is measured on its easiest ones.

## Web closed

| | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| Successful runs | 0 / 0 | 1 / 1 | 1 / 1 |
| Stopped by the limit | 0 | 0 | 0 |
| Total tokens | n/a | 1,862,634 (1,862,634 – 1,862,634) | 2,513,041 (2,513,041 – 2,513,041) |
| Input tokens, not cached | n/a | 62 (62 – 62) | 74 (74 – 74) |
| Cache write tokens | n/a | 107,686 (107,686 – 107,686) | 115,710 (115,710 – 115,710) |
| Cache read tokens | n/a | 1,680,745 (1,680,745 – 1,680,745) | 2,320,807 (2,320,807 – 2,320,807) |
| Output tokens, thinking included | n/a | 74,141 (74,141 – 74,141) | 76,450 (76,450 – 76,450) |
| Thinking tokens | n/a | 19,449 (19,449 – 19,449) | 18,390 (18,390 – 18,390) |
| Time, end to end (s) | n/a | 848 (848 – 848) | 961 (961 – 961) |
| of which build commands (s) | n/a | 283 (283 – 283) | 374 (374 – 374) |
| of which downloading (s) | n/a | 39 (39 – 39) | 44 (44 – 44) |
| Cost at API prices (USD) | n/a | 2.68 (2.68 – 2.68) | 2.92 (2.92 – 2.92) |
| Turns | n/a | 24 (24 – 24) | 30 (30 – 30) |
| Tool calls | n/a | 16 (16 – 16) | 22 (22 – 22) |
| Builds | n/a | 11 (11 – 11) | 14 (14 – 14) |
| Failed builds | n/a | 5 (5 – 5) | 6 (6 – 6) |
| Read from build output (tokens, estimate) | n/a | 11,090 (11,090 – 11,090) | 12,492 (12,492 – 12,492) |
| Read from tool help (tokens, estimate) | n/a | 0 (0 – 0) | 751 (751 – 751) |
| Read from the web (tokens, estimate) | n/a | 1,005 (1,005 – 1,005) | 2,859 (2,859 – 2,859) |

Cumulated after each step: does the learning cost of a tool pay off along the way?

| After step | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| 1-create | n/a | $0.38, 126,567 tokens, 109 s | $0.40, 128,212 tokens, 141 s |
| 2-csv | n/a | $0.82, 276,405 tokens, 230 s | $0.90, 333,124 tokens, 264 s |
| 3-rules | n/a | $1.14, 405,809 tokens, 327 s | $1.33, 623,626 tokens, 414 s |
| 4-mapstruct | n/a | $1.30, 548,395 tokens, 381 s | $1.51, 863,581 tokens, 468 s |
| 5-concurrency | n/a | $1.49, 706,230 tokens, 480 s | $1.67, 1,038,868 tokens, 571 s |
| 6-custom-build | n/a | $1.77, 967,708 tokens, 564 s | $1.91, 1,321,939 tokens, 652 s |
| 7-codegen | n/a | $2.33, 1,492,148 tokens, 730 s | $2.49, 1,990,694 tokens, 846 s |
| 8-signature | n/a | $2.68, 1,862,634 tokens, 848 s | $2.92, 2,513,041 tokens, 961 s |

Each step alone:

| Step | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| 1-create | n/a | $0.38, 126,567 tokens, 109 s, 2 builds, 0 failed | $0.40, 128,212 tokens, 141 s, 1 builds, 0 failed |
| 2-csv | n/a | $0.44, 149,838 tokens, 121 s, 2 builds, 1 failed | $0.49, 204,912 tokens, 123 s, 2 builds, 1 failed |
| 3-rules | n/a | $0.31, 129,404 tokens, 97 s, 1 builds, 0 failed | $0.43, 290,502 tokens, 150 s, 3 builds, 1 failed |
| 4-mapstruct | n/a | $0.16, 142,586 tokens, 54 s, 1 builds, 0 failed | $0.18, 239,955 tokens, 54 s, 1 builds, 0 failed |
| 5-concurrency | n/a | $0.19, 157,835 tokens, 99 s, 1 builds, 1 failed | $0.16, 175,287 tokens, 103 s, 1 builds, 1 failed |
| 6-custom-build | n/a | $0.27, 261,478 tokens, 85 s, 1 builds, 1 failed | $0.24, 283,071 tokens, 81 s, 1 builds, 1 failed |
| 7-codegen | n/a | $0.56, 524,440 tokens, 166 s, 2 builds, 1 failed | $0.58, 668,755 tokens, 194 s, 3 builds, 0 failed |
| 8-signature | n/a | $0.35, 370,486 tokens, 118 s, 1 builds, 1 failed | $0.43, 522,347 tokens, 116 s, 2 builds, 2 failed |

Runs to check by hand: a shell command names an outside URL, on a host that builds need:

- maven run 1: `ls -la /work; java -version 2>&1; mvn -version 2>&1; ls ~/.m2 ~/.m2/repository/org/springframework/boot/spring-boot-starter-parent 2>&1; cat ~/.m2/settings.xml 2>/dev/null; curl -s -m 15 https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot-starter-parent/maven-metadata.xml | tai`
- gradle run 1: `cd /work; ls -la; java -version 2>&1; which gradle; gradle --version 2>&1 | head -20; env | grep -i -E 'proxy|gradle|java'; ls ~/.gradle ~/.m2 2>&1; curl -s -m 15 https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot/maven-metadata.xml | grep -E '<version>(3\.5|4\.)|release' | ta`
