# Campaign pilot-0.12.3-8steps

- Model: `claude-opus-5-6`, effort `high`; Claude Code 2.1.355
- Tools: JeKa 0.12.3, Maven 3.9.16, Gradle 9.9.4; Java 21
- Runs from 2026-12-23T22:34:53+00:00 to 2026-12-23T23:12:03+00:00
- Limit per run: 45 min, 8,000,000 tokens

One run is one session: 1-create, then 2-csv, then 3-rules, then 4-mapstruct, then 5-concurrency, then 6-custom-build, then 7-codegen, then 8-signature. 
Median (min – max) over the **successful** runs. A run succeeds when, after every step, the agent's tests pass and the external acceptance test passes, within the limit. Read the success rate first: a tool with failed runs is measured on its easiest ones.

## Web closed

| | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| Successful runs | 1 / 1 | 1 / 1 | 1 / 1 |
| Stopped by the limit | 0 | 0 | 0 |
| Total tokens | 3,157,263 (3,157,263 – 3,157,263) | 1,862,634 (1,862,634 – 1,862,634) | 2,513,041 (2,513,041 – 2,513,041) |
| Input tokens, not cached | 84 (84 – 84) | 62 (62 – 62) | 74 (74 – 74) |
| Cache write tokens | 138,433 (138,433 – 138,433) | 107,686 (107,686 – 107,686) | 115,710 (115,710 – 115,710) |
| Cache read tokens | 2,944,713 (2,944,713 – 2,944,713) | 1,680,745 (1,680,745 – 1,680,745) | 2,320,807 (2,320,807 – 2,320,807) |
| Output tokens, thinking included | 74,033 (74,033 – 74,033) | 74,141 (74,141 – 74,141) | 76,450 (76,450 – 76,450) |
| Thinking tokens | 15,871 (15,871 – 15,871) | 19,449 (19,449 – 19,449) | 18,390 (18,390 – 18,390) |
| Time, end to end (s) | 898 (898 – 898) | 848 (848 – 848) | 961 (961 – 961) |
| of which build commands (s) | 207 (207 – 207) | 283 (283 – 283) | 374 (374 – 374) |
| of which downloading (s) | 43 (43 – 43) | 39 (39 – 39) | 44 (44 – 44) |
| Cost at API prices (USD) | 3.18 (3.18 – 3.18) | 2.68 (2.68 – 2.68) | 2.92 (2.92 – 2.92) |
| Turns | 40 (40 – 40) | 24 (24 – 24) | 30 (30 – 30) |
| Tool calls | 32 (32 – 32) | 16 (16 – 16) | 22 (22 – 22) |
| Builds | 14 (14 – 14) | 11 (11 – 11) | 14 (14 – 14) |
| Failed builds | 1 (1 – 1) | 5 (5 – 5) | 6 (6 – 6) |
| Read from build output (tokens, estimate) | 17,427 (17,427 – 17,427) | 11,090 (11,090 – 11,090) | 12,492 (12,492 – 12,492) |
| Read from tool help (tokens, estimate) | 1,292 (1,292 – 1,292) | 0 (0 – 0) | 751 (751 – 751) |
| Read from the web (tokens, estimate) | 2,868 (2,868 – 2,868) | 1,005 (1,005 – 1,005) | 2,859 (2,859 – 2,859) |

Cumulated after each step: does the learning cost of a tool pay off along the way?

| After step | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| 1-create | $0.48, 241,273 tokens, 117 s | $0.38, 126,567 tokens, 109 s | $0.40, 128,212 tokens, 141 s |
| 2-csv | $0.95, 541,223 tokens, 239 s | $0.82, 276,405 tokens, 230 s | $0.90, 333,124 tokens, 264 s |
| 3-rules | $1.29, 772,671 tokens, 325 s | $1.14, 405,809 tokens, 327 s | $1.33, 623,626 tokens, 414 s |
| 4-mapstruct | $1.50, 1,027,486 tokens, 379 s | $1.30, 548,395 tokens, 381 s | $1.51, 863,581 tokens, 468 s |
| 5-concurrency | $1.77, 1,317,084 tokens, 536 s | $1.49, 706,230 tokens, 480 s | $1.67, 1,038,868 tokens, 571 s |
| 6-custom-build | $2.11, 1,750,127 tokens, 620 s | $1.77, 967,708 tokens, 564 s | $1.91, 1,321,939 tokens, 652 s |
| 7-codegen | $2.64, 2,395,090 tokens, 746 s | $2.33, 1,492,148 tokens, 730 s | $2.49, 1,990,694 tokens, 846 s |
| 8-signature | $3.18, 3,157,263 tokens, 898 s | $2.68, 1,862,634 tokens, 848 s | $2.92, 2,513,041 tokens, 961 s |

Each step alone:

| Step | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| 1-create | $0.48, 241,273 tokens, 117 s, 4 builds, 0 failed | $0.38, 126,567 tokens, 109 s, 2 builds, 0 failed | $0.40, 128,212 tokens, 141 s, 1 builds, 0 failed |
| 2-csv | $0.47, 299,950 tokens, 123 s, 3 builds, 1 failed | $0.44, 149,838 tokens, 121 s, 2 builds, 1 failed | $0.49, 204,912 tokens, 123 s, 2 builds, 1 failed |
| 3-rules | $0.34, 231,448 tokens, 86 s, 1 builds, 0 failed | $0.31, 129,404 tokens, 97 s, 1 builds, 0 failed | $0.43, 290,502 tokens, 150 s, 3 builds, 1 failed |
| 4-mapstruct | $0.21, 254,815 tokens, 54 s, 1 builds, 0 failed | $0.16, 142,586 tokens, 54 s, 1 builds, 0 failed | $0.18, 239,955 tokens, 54 s, 1 builds, 0 failed |
| 5-concurrency | $0.27, 289,598 tokens, 156 s, 1 builds, 0 failed | $0.19, 157,835 tokens, 99 s, 1 builds, 1 failed | $0.16, 175,287 tokens, 103 s, 1 builds, 1 failed |
| 6-custom-build | $0.34, 433,043 tokens, 85 s, 2 builds, 0 failed | $0.27, 261,478 tokens, 85 s, 1 builds, 1 failed | $0.24, 283,071 tokens, 81 s, 1 builds, 1 failed |
| 7-codegen | $0.53, 644,963 tokens, 125 s, 1 builds, 0 failed | $0.56, 524,440 tokens, 166 s, 2 builds, 1 failed | $0.58, 668,755 tokens, 194 s, 3 builds, 0 failed |
| 8-signature | $0.54, 762,173 tokens, 153 s, 1 builds, 0 failed | $0.35, 370,486 tokens, 118 s, 1 builds, 1 failed | $0.43, 522,347 tokens, 116 s, 2 builds, 2 failed |

Runs to check by hand: a shell command names an outside URL, on a host that builds need:

- jeka run 1: `cd /work; ls -la; which -a java jeka mvn gradle; java -version 2>&1; ls -la ~ ~/.jeka ~/.m2 2>&1 | head -50; env | grep -i -E 'proxy|java|jeka'; curl -sS -m 20 https://repo1.maven.org/maven2/dev/jeka/jeka-core/maven-metadata.xml | tail -30; curl -sS -m 20 https://repo1.maven.org/maven2/org/springfra`
- maven run 1: `ls -la /work; java -version 2>&1; mvn -version 2>&1; ls ~/.m2 ~/.m2/repository/org/springframework/boot/spring-boot-starter-parent 2>&1; cat ~/.m2/settings.xml 2>/dev/null; curl -s -m 15 https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot-starter-parent/maven-metadata.xml | tai`
- gradle run 1: `cd /work; ls -la; java -version 2>&1; which gradle; gradle --version 2>&1 | head -20; env | grep -i -E 'proxy|gradle|java'; ls ~/.gradle ~/.m2 2>&1; curl -s -m 15 https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot/maven-metadata.xml | grep -E '<version>(3\.5|4\.)|release' | ta`
