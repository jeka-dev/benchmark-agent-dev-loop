# Campaign pilot-0.12.2

- Model: `claude-opus-5-6`, effort `high`; Claude Code 2.1.355
- Tools: JeKa 0.12.2, Maven 3.9.16, Gradle 9.9.4; Java 21
- Runs from 2026-12-23T08:41:25+00:00 to 2026-12-23T09:10:20+00:00
- Limit per run: 45 min, 8,000,000 tokens

One run is one session: 1-create, then 2-csv, then 3-rules, then 4-mapstruct, then 5-concurrency, then 6-custom-build. 
Median (min – max) over the **successful** runs. A run succeeds when, after every step, the agent's tests pass and the external acceptance test passes, within the limit. Read the success rate first: a tool with failed runs is measured on its easiest ones.

## Web closed

| | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| Successful runs | 1 / 1 | 1 / 1 | 1 / 1 |
| Stopped by the limit | 0 | 0 | 0 |
| Total tokens | 2,276,860 (2,276,860 – 2,276,860) | 1,265,135 (1,265,135 – 1,265,135) | 1,160,630 (1,160,630 – 1,160,630) |
| Input tokens, not cached | 64 (64 – 64) | 50 (50 – 50) | 48 (48 – 48) |
| Cache write tokens | 117,644 (117,644 – 117,644) | 76,592 (76,592 – 76,592) | 71,715 (71,715 – 71,715) |
| Cache read tokens | 2,109,857 (2,109,857 – 2,109,857) | 1,136,391 (1,136,391 – 1,136,391) | 1,037,656 (1,037,656 – 1,037,656) |
| Output tokens, thinking included | 49,295 (49,295 – 49,295) | 52,102 (52,102 – 52,102) | 51,211 (51,211 – 51,211) |
| Thinking tokens | 9,896 (9,896 – 9,896) | 12,763 (12,763 – 12,763) | 11,931 (11,931 – 11,931) |
| Time, end to end (s) | 618 (618 – 618) | 664 (664 – 664) | 667 (667 – 667) |
| of which build commands (s) | 230 (230 – 230) | 266 (266 – 266) | 279 (279 – 279) |
| of which downloading (s) | 24 (24 – 24) | 29 (29 – 29) | 34 (34 – 34) |
| Cost at API prices (USD) | 2.35 (2.35 – 2.35) | 1.88 (1.88 – 1.88) | 1.81 (1.81 – 1.81) |
| Turns | 30 (30 – 30) | 20 (20 – 20) | 19 (19 – 19) |
| Tool calls | 24 (24 – 24) | 14 (14 – 14) | 13 (13 – 13) |
| Builds | 11 (11 – 11) | 11 (11 – 11) | 9 (9 – 9) |
| Failed builds | 1 (1 – 1) | 3 (3 – 3) | 4 (4 – 4) |
| Read from build output (tokens, estimate) | 18,034 (18,034 – 18,034) | 9,844 (9,844 – 9,844) | 7,798 (7,798 – 7,798) |
| Read from tool help (tokens, estimate) | 1,181 (1,181 – 1,181) | 0 (0 – 0) | 570 (570 – 570) |
| Read from the web (tokens, estimate) | 1,940 (1,940 – 1,940) | 1,466 (1,466 – 1,466) | 706 (706 – 706) |

Cumulated after each step: does the learning cost of a tool pay off along the way?

| After step | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| 1-create | $0.62, 279,115 tokens, 116 s | $0.39, 128,481 tokens, 110 s | $0.36, 123,445 tokens, 147 s |
| 2-csv | $0.97, 555,704 tokens, 212 s | $0.79, 321,307 tokens, 234 s | $0.74, 305,446 tokens, 274 s |
| 3-rules | $1.30, 802,684 tokens, 302 s | $1.12, 515,303 tokens, 337 s | $1.10, 431,746 tokens, 377 s |
| 4-mapstruct | $1.50, 1,079,177 tokens, 359 s | $1.33, 737,160 tokens, 416 s | $1.25, 571,345 tokens, 426 s |
| 5-concurrency | $1.77, 1,391,427 tokens, 484 s | $1.57, 985,484 tokens, 567 s | $1.50, 807,594 tokens, 553 s |
| 6-custom-build | $2.35, 2,276,860 tokens, 618 s | $1.88, 1,265,135 tokens, 664 s | $1.81, 1,160,630 tokens, 667 s |

Each step alone:

| Step | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| 1-create | $0.62, 279,115 tokens, 116 s, 3 builds, 0 failed | $0.39, 128,481 tokens, 110 s, 2 builds, 0 failed | $0.36, 123,445 tokens, 147 s, 1 builds, 0 failed |
| 2-csv | $0.35, 276,589 tokens, 95 s, 1 builds, 0 failed | $0.40, 192,826 tokens, 124 s, 2 builds, 1 failed | $0.38, 182,001 tokens, 127 s, 2 builds, 1 failed |
| 3-rules | $0.33, 246,980 tokens, 91 s, 1 builds, 0 failed | $0.33, 193,996 tokens, 103 s, 2 builds, 0 failed | $0.36, 126,300 tokens, 103 s, 1 builds, 0 failed |
| 4-mapstruct | $0.20, 276,493 tokens, 56 s, 1 builds, 0 failed | $0.22, 221,857 tokens, 79 s, 2 builds, 0 failed | $0.15, 139,599 tokens, 49 s, 1 builds, 0 failed |
| 5-concurrency | $0.27, 312,250 tokens, 126 s, 2 builds, 0 failed | $0.24, 248,324 tokens, 152 s, 2 builds, 1 failed | $0.24, 236,249 tokens, 127 s, 2 builds, 1 failed |
| 6-custom-build | $0.58, 885,433 tokens, 133 s, 3 builds, 1 failed | $0.31, 279,651 tokens, 97 s, 1 builds, 1 failed | $0.31, 353,036 tokens, 114 s, 2 builds, 2 failed |

Runs to check by hand: a shell command names an outside URL, on a host that builds need:

- jeka run 1: `cd /work; ls -la; java -version 2>&1; which jeka mvn gradle; ls -la ~/.jeka ~/.m2 2>&1 | head; env | grep -i -E 'jeka|java|proxy'; curl -sI https://repo1.maven.org/maven2/ | head -3; curl -s https://repo1.maven.org/maven2/dev/jeka/jeka-core/maven-metadata.xml | tail -30; curl -s https://repo1.maven.`
- maven run 1: `cd /work; ls -la; java -version 2>&1; mvn -version 2>&1; ls ~/.m2 ~/.m2/repository/org/springframework/boot/spring-boot 2>&1; cat ~/.m2/settings.xml; curl -s -m 15 https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot-starter-parent/maven-metadata.xml | grep -v -E 'M[0-9]|RC' | t`
- gradle run 1: `cd /work; ls -la; java -version 2>&1; gradle --version 2>&1 | head -20; ls ~/.gradle ~/.m2 2>&1; env | grep -i -E 'proxy|gradle|java'; curl -sS -m 20 https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot/maven-metadata.xml | grep -E '<release>|<version>(3\.5|4)' | tail -30; curl `

## Web open

| | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| Successful runs | 1 / 1 | 1 / 1 | 1 / 1 |
| Stopped by the limit | 0 | 0 | 0 |
| Total tokens | 2,360,189 (2,360,189 – 2,360,189) | 1,351,428 (1,351,428 – 1,351,428) | 936,659 (936,659 – 936,659) |
| Input tokens, not cached | 70 (70 – 70) | 50 (50 – 50) | 42 (42 – 42) |
| Cache write tokens | 111,113 (111,113 – 111,113) | 88,738 (88,738 – 88,738) | 74,438 (74,438 – 74,438) |
| Cache read tokens | 2,190,454 (2,190,454 – 2,190,454) | 1,201,331 (1,201,331 – 1,201,331) | 812,933 (812,933 – 812,933) |
| Output tokens, thinking included | 58,552 (58,552 – 58,552) | 61,309 (61,309 – 61,309) | 49,246 (49,246 – 49,246) |
| Thinking tokens | 13,062 (13,062 – 13,062) | 11,372 (11,372 – 11,372) | 11,132 (11,132 – 11,132) |
| Time, end to end (s) | 806 (806 – 806) | 718 (718 – 718) | 655 (655 – 655) |
| of which build commands (s) | 297 (297 – 297) | 258 (258 – 258) | 284 (284 – 284) |
| of which downloading (s) | 33 (33 – 33) | 33 (33 – 33) | 32 (32 – 32) |
| Cost at API prices (USD) | 2.50 (2.50 – 2.50) | 2.18 (2.18 – 2.18) | 1.74 (1.74 – 1.74) |
| Turns | 33 (33 – 33) | 20 (20 – 20) | 16 (16 – 16) |
| Tool calls | 27 (27 – 27) | 14 (14 – 14) | 10 (10 – 10) |
| Builds | 10 (10 – 10) | 10 (10 – 10) | 7 (7 – 7) |
| Failed builds | 1 (1 – 1) | 4 (4 – 4) | 0 (0 – 0) |
| Read from build output (tokens, estimate) | 9,654 (9,654 – 9,654) | 11,956 (11,956 – 11,956) | 10,495 (10,495 – 10,495) |
| Read from tool help (tokens, estimate) | 2,024 (2,024 – 2,024) | 0 (0 – 0) | 769 (769 – 769) |
| Read from the web (tokens, estimate) | 6,318 (6,318 – 6,318) | 327 (327 – 327) | 86 (86 – 86) |

Cumulated after each step: does the learning cost of a tool pay off along the way?

| After step | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| 1-create | $0.55, 259,633 tokens, 137 s | $0.42, 152,940 tokens, 117 s | $0.38, 125,670 tokens, 137 s |
| 2-csv | $0.97, 641,225 tokens, 243 s | $0.95, 369,019 tokens, 254 s | $0.71, 259,307 tokens, 233 s |
| 3-rules | $1.35, 883,082 tokens, 365 s | $1.37, 588,681 tokens, 356 s | $1.05, 380,946 tokens, 328 s |
| 4-mapstruct | $1.67, 1,336,106 tokens, 448 s | $1.56, 754,104 tokens, 421 s | $1.20, 516,660 tokens, 376 s |
| 5-concurrency | $1.99, 1,749,090 tokens, 676 s | $1.85, 1,030,730 tokens, 604 s | $1.49, 751,994 tokens, 547 s |
| 6-custom-build | $2.50, 2,360,189 tokens, 806 s | $2.18, 1,351,428 tokens, 718 s | $1.74, 936,659 tokens, 655 s |

Each step alone:

| Step | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| 1-create | $0.55, 259,633 tokens, 137 s, 3 builds, 0 failed | $0.42, 152,940 tokens, 117 s, 2 builds, 0 failed | $0.38, 125,670 tokens, 137 s, 1 builds, 0 failed |
| 2-csv | $0.42, 381,592 tokens, 106 s, 1 builds, 0 failed | $0.54, 216,079 tokens, 137 s, 2 builds, 1 failed | $0.33, 133,637 tokens, 96 s, 1 builds, 0 failed |
| 3-rules | $0.38, 241,857 tokens, 122 s, 1 builds, 0 failed | $0.41, 219,662 tokens, 102 s, 1 builds, 0 failed | $0.34, 121,639 tokens, 95 s, 1 builds, 0 failed |
| 4-mapstruct | $0.31, 453,024 tokens, 83 s, 1 builds, 0 failed | $0.19, 165,423 tokens, 65 s, 1 builds, 0 failed | $0.15, 135,714 tokens, 48 s, 1 builds, 0 failed |
| 5-concurrency | $0.33, 412,984 tokens, 228 s, 2 builds, 0 failed | $0.29, 276,626 tokens, 184 s, 2 builds, 2 failed | $0.29, 235,334 tokens, 171 s, 2 builds, 0 failed |
| 6-custom-build | $0.50, 611,099 tokens, 130 s, 2 builds, 1 failed | $0.33, 320,698 tokens, 114 s, 2 builds, 1 failed | $0.25, 184,665 tokens, 108 s, 1 builds, 0 failed |
