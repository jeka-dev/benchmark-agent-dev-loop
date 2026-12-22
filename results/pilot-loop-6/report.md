# Campaign pilot-loop-6

- Model: `claude-opus-5-6`, effort `high`; Claude Code 2.1.355
- Tools: JeKa 0.12.0, Maven 3.9.16, Gradle 9.9.4; Java 21
- Runs from 2026-12-22T13:35:38+00:00 to 2026-12-22T14:04:11+00:00
- Limit per run: 45 min, 8,000,000 tokens

One run is one session: 1-create, then 2-csv, then 3-rules, then 4-mapstruct, then 5-concurrency, then 6-custom-build. 
Median (min – max) over the **successful** runs. A run succeeds when, after every step, the agent's tests pass and the external acceptance test passes, within the limit. Read the success rate first: a tool with failed runs is measured on its easiest ones.

## Web closed

| | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| Successful runs | 1 / 1 | 1 / 1 | 1 / 1 |
| Stopped by the limit | 0 | 0 | 0 |
| Total tokens | 2,897,631 (2,897,631 – 2,897,631) | 1,193,661 (1,193,661 – 1,193,661) | 1,291,341 (1,291,341 – 1,291,341) |
| Input tokens, not cached | 84 (84 – 84) | 46 (46 – 46) | 50 (50 – 50) |
| Cache write tokens | 118,375 (118,375 – 118,375) | 81,341 (81,341 – 81,341) | 77,634 (77,634 – 77,634) |
| Cache read tokens | 2,722,408 (2,722,408 – 2,722,408) | 1,056,610 (1,056,610 – 1,056,610) | 1,164,773 (1,164,773 – 1,164,773) |
| Output tokens, thinking included | 56,764 (56,764 – 56,764) | 55,664 (55,664 – 55,664) | 48,884 (48,884 – 48,884) |
| Thinking tokens | 10,620 (10,620 – 10,620) | 13,893 (13,893 – 13,893) | 10,935 (10,935 – 10,935) |
| Time, end to end (s) | 744 (744 – 744) | 721 (721 – 721) | 650 (650 – 650) |
| of which build commands (s) | 129 (129 – 129) | 299 (299 – 299) | 276 (276 – 276) |
| of which downloading (s) | 28 (28 – 28) | 33 (33 – 33) | 29 (29 – 29) |
| Cost at API prices (USD) | 2.63 (2.63 – 2.63) | 1.98 (1.98 – 1.98) | 1.83 (1.83 – 1.83) |
| Turns | 42 (42 – 42) | 18 (18 – 18) | 20 (20 – 20) |
| Tool calls | 36 (36 – 36) | 12 (12 – 12) | 14 (14 – 14) |
| Builds | 6 (6 – 6) | 9 (9 – 9) | 9 (9 – 9) |
| Failed builds | 1 (1 – 1) | 3 (3 – 3) | 4 (4 – 4) |
| Read from build output (tokens, estimate) | 2,110 (2,110 – 2,110) | 10,163 (10,163 – 10,163) | 12,206 (12,206 – 12,206) |
| Read from tool help (tokens, estimate) | 2,463 (2,463 – 2,463) | 305 (305 – 305) | 562 (562 – 562) |
| Read from the web (tokens, estimate) | 3,845 (3,845 – 3,845) | 655 (655 – 655) | 931 (931 – 931) |

Cumulated after each step: does the learning cost of a tool pay off along the way?

| After step | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| 1-create | $0.68, 480,938 tokens, 173 s | $0.39, 127,684 tokens, 119 s | $0.37, 124,345 tokens, 143 s |
| 2-csv | $1.09, 819,449 tokens, 286 s | $0.85, 280,073 tokens, 246 s | $0.74, 307,059 tokens, 246 s |
| 3-rules | $1.61, 1,329,816 tokens, 424 s | $1.26, 489,221 tokens, 384 s | $1.15, 506,335 tokens, 370 s |
| 4-mapstruct | $1.83, 1,717,307 tokens, 478 s | $1.41, 645,245 tokens, 440 s | $1.29, 657,257 tokens, 417 s |
| 5-concurrency | $2.09, 2,142,612 tokens, 637 s | $1.64, 903,209 tokens, 600 s | $1.56, 912,741 tokens, 556 s |
| 6-custom-build | $2.63, 2,897,631 tokens, 744 s | $1.98, 1,193,661 tokens, 721 s | $1.83, 1,291,341 tokens, 650 s |

Each step alone:

| Step | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| 1-create | $0.68, 480,938 tokens, 173 s, 3 builds, 1 failed | $0.39, 127,684 tokens, 119 s, 1 builds, 0 failed | $0.37, 124,345 tokens, 143 s, 1 builds, 0 failed |
| 2-csv | $0.41, 338,511 tokens, 113 s, 0 builds, 0 failed | $0.46, 152,389 tokens, 127 s, 2 builds, 1 failed | $0.37, 182,714 tokens, 102 s, 2 builds, 1 failed |
| 3-rules | $0.53, 510,367 tokens, 138 s, 0 builds, 0 failed | $0.41, 209,148 tokens, 139 s, 2 builds, 0 failed | $0.41, 199,276 tokens, 125 s, 2 builds, 1 failed |
| 4-mapstruct | $0.22, 387,491 tokens, 54 s, 0 builds, 0 failed | $0.15, 156,024 tokens, 56 s, 1 builds, 0 failed | $0.14, 150,922 tokens, 47 s, 1 builds, 0 failed |
| 5-concurrency | $0.25, 425,305 tokens, 158 s, 1 builds, 0 failed | $0.23, 257,964 tokens, 160 s, 2 builds, 1 failed | $0.26, 255,484 tokens, 139 s, 2 builds, 1 failed |
| 6-custom-build | $0.54, 755,019 tokens, 107 s, 2 builds, 0 failed | $0.34, 290,452 tokens, 121 s, 1 builds, 1 failed | $0.28, 378,600 tokens, 94 s, 1 builds, 1 failed |

Runs to check by hand: a shell command names an outside URL, on a host that builds need:

- jeka run 1: `cd /work; ls -la; which jeka java mvn; java -version 2>&1; ls ~/.jeka ~/.m2 2>&1 | head -30; env | grep -i -E 'jeka|java|proxy'; curl -s https://repo1.maven.org/maven2/dev/jeka/jeka-core/maven-metadata.xml | tail -30; curl -s https://repo1.maven.org/maven2/dev/jeka/springboot-plugin/maven-metadata.x`
- maven run 1: `cd /work; ls -la; java -version 2>&1; mvn -v; ls ~/.m2 ~/.m2/repository/org/springframework/boot/spring-boot-starter-parent 2>&1; cat ~/.m2/settings.xml; curl -s -m 20 https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot-starter-parent/maven-metadata.xml | grep -E '<version>|rel`
- gradle run 1: `cd /work; ls -la; java -version 2>&1; gradle --version 2>&1 | head -20; ls ~/.gradle ~/.m2 2>&1; env | grep -i -E 'proxy|gradle|java' ; curl -sS -m 15 https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot/maven-metadata.xml | grep -E '<version>(3\.5|4\.)' | grep -v -E 'M|RC' | ta`

## Web open

| | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| Successful runs | 1 / 1 | 1 / 1 | 1 / 1 |
| Stopped by the limit | 0 | 0 | 0 |
| Total tokens | 2,547,606 (2,547,606 – 2,547,606) | 1,493,541 (1,493,541 – 1,493,541) | 1,765,787 (1,765,787 – 1,765,787) |
| Input tokens, not cached | 72 (72 – 72) | 56 (56 – 56) | 62 (62 – 62) |
| Cache write tokens | 126,171 (126,171 – 126,171) | 82,008 (82,008 – 82,008) | 83,546 (83,546 – 83,546) |
| Cache read tokens | 2,369,767 (2,369,767 – 2,369,767) | 1,360,791 (1,360,791 – 1,360,791) | 1,626,557 (1,626,557 – 1,626,557) |
| Output tokens, thinking included | 51,596 (51,596 – 51,596) | 50,686 (50,686 – 50,686) | 55,622 (55,622 – 55,622) |
| Thinking tokens | 11,217 (11,217 – 11,217) | 12,106 (12,106 – 12,106) | 11,657 (11,657 – 11,657) |
| Time, end to end (s) | 643 (643 – 643) | 659 (659 – 659) | 704 (704 – 704) |
| of which build commands (s) | 228 (228 – 228) | 246 (246 – 246) | 349 (349 – 349) |
| of which downloading (s) | 29 (29 – 29) | 37 (37 – 37) | 33 (33 – 33) |
| Cost at API prices (USD) | 2.52 (2.52 – 2.52) | 1.94 (1.94 – 1.94) | 2.11 (2.11 – 2.11) |
| Turns | 35 (35 – 35) | 23 (23 – 23) | 34 (34 – 34) |
| Tool calls | 29 (29 – 29) | 17 (17 – 17) | 28 (28 – 28) |
| Builds | 13 (13 – 13) | 9 (9 – 9) | 19 (19 – 19) |
| Failed builds | 1 (1 – 1) | 3 (3 – 3) | 6 (6 – 6) |
| Read from build output (tokens, estimate) | 12,668 (12,668 – 12,668) | 9,523 (9,523 – 9,523) | 9,275 (9,275 – 9,275) |
| Read from tool help (tokens, estimate) | 671 (671 – 671) | 0 (0 – 0) | 702 (702 – 702) |
| Read from the web (tokens, estimate) | 4,080 (4,080 – 4,080) | 1,776 (1,776 – 1,776) | 1,000 (1,000 – 1,000) |

Cumulated after each step: does the learning cost of a tool pay off along the way?

| After step | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| 1-create | $0.64, 380,340 tokens, 139 s | $0.43, 155,059 tokens, 129 s | $0.40, 127,222 tokens, 155 s |
| 2-csv | $1.03, 731,738 tokens, 232 s | $0.84, 407,822 tokens, 275 s | $0.72, 308,575 tokens, 246 s |
| 3-rules | $1.41, 1,075,985 tokens, 319 s | $1.16, 541,331 tokens, 372 s | $1.14, 559,616 tokens, 363 s |
| 4-mapstruct | $1.62, 1,454,088 tokens, 363 s | $1.32, 758,857 tokens, 429 s | $1.35, 846,045 tokens, 413 s |
| 5-concurrency | $1.85, 1,764,898 tokens, 534 s | $1.60, 1,097,972 tokens, 540 s | $1.82, 1,366,964 tokens, 618 s |
| 6-custom-build | $2.52, 2,547,606 tokens, 643 s | $1.94, 1,493,541 tokens, 659 s | $2.11, 1,765,787 tokens, 704 s |

Each step alone:

| Step | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| 1-create | $0.64, 380,340 tokens, 139 s, 5 builds, 1 failed | $0.43, 155,059 tokens, 129 s, 2 builds, 0 failed | $0.40, 127,222 tokens, 155 s, 1 builds, 0 failed |
| 2-csv | $0.39, 351,398 tokens, 92 s, 2 builds, 0 failed | $0.41, 252,763 tokens, 146 s, 3 builds, 2 failed | $0.33, 181,353 tokens, 92 s, 2 builds, 0 failed |
| 3-rules | $0.38, 344,247 tokens, 88 s, 1 builds, 0 failed | $0.32, 133,509 tokens, 97 s, 1 builds, 0 failed | $0.42, 251,041 tokens, 117 s, 4 builds, 2 failed |
| 4-mapstruct | $0.21, 378,103 tokens, 44 s, 1 builds, 0 failed | $0.16, 217,526 tokens, 56 s, 1 builds, 0 failed | $0.21, 286,429 tokens, 50 s, 2 builds, 0 failed |
| 5-concurrency | $0.23, 310,810 tokens, 171 s, 2 builds, 0 failed | $0.28, 339,115 tokens, 111 s, 1 builds, 1 failed | $0.47, 520,919 tokens, 205 s, 7 builds, 3 failed |
| 6-custom-build | $0.66, 782,708 tokens, 108 s, 2 builds, 0 failed | $0.34, 395,569 tokens, 119 s, 1 builds, 0 failed | $0.29, 398,823 tokens, 86 s, 3 builds, 1 failed |
