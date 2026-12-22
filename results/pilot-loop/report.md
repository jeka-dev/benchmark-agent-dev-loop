# Campaign pilot-loop

- Model: `claude-opus-5-6`, effort `high`; Claude Code 2.1.355
- Tools: JeKa 0.12.0, Maven 3.9.16, Gradle 9.9.4; Java 21
- Runs from 2026-12-22T09:09:39+00:00 to 2026-12-22T09:34:25+00:00
- Limit per run: 45 min, 8,000,000 tokens

One run is one session: 1-create, then 2-csv, then 3-rules, then 4-mapstruct, then 5-concurrency. 
Median (min – max) over the **successful** runs. A run succeeds when, after every step, the agent's tests pass and the external acceptance test passes, within the limit. Read the success rate first: a tool with failed runs is measured on its easiest ones.

## Web closed

| | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| Successful runs | 1 / 1 | 1 / 1 | 1 / 1 |
| Stopped by the limit | 0 | 0 | 0 |
| Total tokens | 1,207,534 (1,207,534 – 1,207,534) | 925,771 (925,771 – 925,771) | 1,177,367 (1,177,367 – 1,177,367) |
| Input tokens, not cached | 50 (50 – 50) | 38 (38 – 38) | 48 (48 – 48) |
| Cache write tokens | 68,103 (68,103 – 68,103) | 67,586 (67,586 – 67,586) | 65,964 (65,964 – 65,964) |
| Cache read tokens | 1,095,450 (1,095,450 – 1,095,450) | 805,746 (805,746 – 805,746) | 1,064,773 (1,064,773 – 1,064,773) |
| Output tokens, thinking included | 43,931 (43,931 – 43,931) | 52,401 (52,401 – 52,401) | 46,582 (46,582 – 46,582) |
| Thinking tokens | 7,897 (7,897 – 7,897) | 12,048 (12,048 – 12,048) | 9,494 (9,494 – 9,494) |
| Time, end to end (s) | 568 (568 – 568) | 578 (578 – 578) | 582 (582 – 582) |
| of which build commands (s) | 194 (194 – 194) | 186 (186 – 186) | 172 (172 – 172) |
| of which downloading (s) | 20 (20 – 20) | 24 (24 – 24) | 23 (23 – 23) |
| Cost at API prices (USD) | 1.64 (1.64 – 1.64) | 1.75 (1.75 – 1.75) | 1.67 (1.67 – 1.67) |
| Turns | 23 (23 – 23) | 15 (15 – 15) | 20 (20 – 20) |
| Tool calls | 18 (18 – 18) | 10 (10 – 10) | 15 (15 – 15) |
| Builds | 8 (8 – 8) | 8 (8 – 8) | 7 (7 – 7) |
| Failed builds | 0 (0 – 0) | 3 (3 – 3) | 3 (3 – 3) |
| Read from build output (tokens, estimate) | 8,898 (8,898 – 8,898) | 7,123 (7,123 – 7,123) | 3,889 (3,889 – 3,889) |
| Read from tool help (tokens, estimate) | 2,335 (2,335 – 2,335) | 0 (0 – 0) | 643 (643 – 643) |
| Read from the web (tokens, estimate) | 572 (572 – 572) | 0 (0 – 0) | 77 (77 – 77) |

Cumulated after each step: does the learning cost of a tool pay off along the way?

| After step | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| 1-create | $0.54, 266,665 tokens, 140 s | $0.40, 130,509 tokens, 118 s | $0.39, 126,048 tokens, 132 s |
| 2-csv | $0.87, 494,679 tokens, 235 s | $0.93, 291,147 tokens, 261 s | $0.78, 357,624 tokens, 243 s |
| 3-rules | $1.20, 709,970 tokens, 340 s | $1.27, 429,021 tokens, 362 s | $1.21, 618,744 tokens, 364 s |
| 4-mapstruct | $1.39, 944,559 tokens, 402 s | $1.43, 579,346 tokens, 414 s | $1.39, 843,030 tokens, 423 s |
| 5-concurrency | $1.64, 1,207,534 tokens, 568 s | $1.75, 925,771 tokens, 578 s | $1.67, 1,177,367 tokens, 582 s |

Each step alone:

| Step | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| 1-create | $0.54, 266,665 tokens, 140 s, 3 builds, 0 failed | $0.40, 130,509 tokens, 118 s, 2 builds, 0 failed | $0.39, 126,048 tokens, 132 s, 1 builds, 0 failed |
| 2-csv | $0.34, 228,014 tokens, 95 s, 2 builds, 0 failed | $0.53, 160,638 tokens, 143 s, 2 builds, 1 failed | $0.39, 231,576 tokens, 111 s, 2 builds, 1 failed |
| 3-rules | $0.33, 215,291 tokens, 105 s, 1 builds, 0 failed | $0.34, 137,874 tokens, 101 s, 1 builds, 0 failed | $0.43, 261,120 tokens, 121 s, 1 builds, 1 failed |
| 4-mapstruct | $0.19, 234,589 tokens, 62 s, 1 builds, 0 failed | $0.16, 150,325 tokens, 52 s, 1 builds, 0 failed | $0.18, 224,286 tokens, 58 s, 1 builds, 0 failed |
| 5-concurrency | $0.25, 262,975 tokens, 166 s, 1 builds, 0 failed | $0.32, 346,425 tokens, 164 s, 2 builds, 2 failed | $0.28, 334,337 tokens, 160 s, 2 builds, 1 failed |

Runs to check by hand: a shell command names an outside URL, on a host that builds need:

- jeka run 1: `cd /work; ls -la; which java jeka mvn gradle; java -version 2>&1; ls ~/.jeka ~/.m2 2>&1 | head; env | grep -i -E 'java|jeka|proxy'; curl -s https://repo1.maven.org/maven2/dev/jeka/jeka-core/maven-metadata.xml | tail -25; curl -s https://repo1.maven.org/maven2/dev/jeka/springboot-plugin/maven-metadat`
- maven run 1: `cd /work; ls -la; java -version 2>&1; mvn -version 2>&1; ls ~/.m2 ~/.m2/repository/org/springframework/boot/spring-boot-starter-parent 2>&1; cat ~/.m2/settings.xml; curl -s -m 20 https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot-starter-parent/maven-metadata.xml | grep -v -E `
- gradle run 1: `ls -la; java -version 2>&1; gradle --version 2>&1; ls ~/.gradle ~/.m2 2>&1; env | grep -i -E 'proxy|gradle|java'; curl -sI -m 10 https://repo.maven.apache.org/maven2/ | head -1; curl -s -m 10 https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot/maven-metadata.xml | grep -E '<ver`

## Web open

| | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| Successful runs | 1 / 1 | 1 / 1 | 1 / 1 |
| Stopped by the limit | 0 | 0 | 0 |
| Total tokens | 1,335,110 (1,335,110 – 1,335,110) | 1,086,103 (1,086,103 – 1,086,103) | 799,272 (799,272 – 799,272) |
| Input tokens, not cached | 50 (50 – 50) | 44 (44 – 44) | 38 (38 – 38) |
| Cache write tokens | 77,319 (77,319 – 77,319) | 64,060 (64,060 – 64,060) | 56,816 (56,816 – 56,816) |
| Cache read tokens | 1,211,817 (1,211,817 – 1,211,817) | 971,299 (971,299 – 971,299) | 697,711 (697,711 – 697,711) |
| Output tokens, thinking included | 45,924 (45,924 – 45,924) | 50,700 (50,700 – 50,700) | 44,707 (44,707 – 44,707) |
| Thinking tokens | 7,903 (7,903 – 7,903) | 9,950 (9,950 – 9,950) | 10,179 (10,179 – 10,179) |
| Time, end to end (s) | 610 (610 – 610) | 612 (612 – 612) | 571 (571 – 571) |
| of which build commands (s) | 260 (260 – 260) | 236 (236 – 236) | 234 (234 – 234) |
| of which downloading (s) | 27 (27 – 27) | 21 (21 – 21) | 27 (27 – 27) |
| Cost at API prices (USD) | 1.78 (1.78 – 1.78) | 1.72 (1.72 – 1.72) | 1.49 (1.49 – 1.49) |
| Turns | 23 (23 – 23) | 18 (18 – 18) | 15 (15 – 15) |
| Tool calls | 18 (18 – 18) | 13 (13 – 13) | 10 (10 – 10) |
| Builds | 10 (10 – 10) | 8 (8 – 8) | 7 (7 – 7) |
| Failed builds | 1 (1 – 1) | 2 (2 – 2) | 2 (2 – 2) |
| Read from build output (tokens, estimate) | 8,014 (8,014 – 8,014) | 5,517 (5,517 – 5,517) | 4,604 (4,604 – 4,604) |
| Read from tool help (tokens, estimate) | 7,037 (7,037 – 7,037) | 450 (450 – 450) | 681 (681 – 681) |
| Read from the web (tokens, estimate) | 1,527 (1,527 – 1,527) | 444 (444 – 444) | 253 (253 – 253) |

Cumulated after each step: does the learning cost of a tool pay off along the way?

| After step | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| 1-create | $0.52, 290,754 tokens, 139 s | $0.39, 127,157 tokens, 118 s | $0.36, 125,591 tokens, 135 s |
| 2-csv | $1.00, 537,782 tokens, 262 s | $0.93, 322,663 tokens, 271 s | $0.70, 306,667 tokens, 233 s |
| 3-rules | $1.36, 774,812 tokens, 366 s | $1.29, 527,264 tokens, 393 s | $1.08, 430,382 tokens, 363 s |
| 4-mapstruct | $1.55, 1,041,376 tokens, 420 s | $1.46, 750,219 tokens, 453 s | $1.24, 567,224 tokens, 424 s |
| 5-concurrency | $1.78, 1,335,110 tokens, 610 s | $1.72, 1,086,103 tokens, 612 s | $1.49, 799,272 tokens, 571 s |

Each step alone:

| Step | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| 1-create | $0.52, 290,754 tokens, 139 s, 4 builds, 0 failed | $0.39, 127,157 tokens, 118 s, 1 builds, 0 failed | $0.36, 125,591 tokens, 135 s, 1 builds, 0 failed |
| 2-csv | $0.48, 247,028 tokens, 123 s, 2 builds, 1 failed | $0.53, 195,506 tokens, 153 s, 2 builds, 2 failed | $0.34, 181,076 tokens, 98 s, 2 builds, 0 failed |
| 3-rules | $0.36, 237,030 tokens, 104 s, 1 builds, 0 failed | $0.36, 204,601 tokens, 122 s, 2 builds, 0 failed | $0.38, 123,715 tokens, 130 s, 1 builds, 1 failed |
| 4-mapstruct | $0.19, 266,564 tokens, 54 s, 1 builds, 0 failed | $0.17, 222,955 tokens, 60 s, 1 builds, 0 failed | $0.16, 136,842 tokens, 61 s, 1 builds, 0 failed |
| 5-concurrency | $0.23, 293,734 tokens, 190 s, 2 builds, 0 failed | $0.26, 335,884 tokens, 159 s, 2 builds, 0 failed | $0.24, 232,048 tokens, 147 s, 2 builds, 1 failed |
