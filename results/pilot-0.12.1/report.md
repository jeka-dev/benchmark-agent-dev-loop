# Campaign pilot-0.12.1

- Model: `claude-opus-5-6`, effort `high`; Claude Code 2.1.355
- Tools: JeKa 0.12.1, Maven 3.9.16, Gradle 9.9.4; Java 21
- Runs from 2026-12-23T04:22:26+00:00 to 2026-12-23T04:51:13+00:00
- Limit per run: 45 min, 8,000,000 tokens

One run is one session: 1-create, then 2-csv, then 3-rules, then 4-mapstruct, then 5-concurrency, then 6-custom-build. 
Median (min – max) over the **successful** runs. A run succeeds when, after every step, the agent's tests pass and the external acceptance test passes, within the limit. Read the success rate first: a tool with failed runs is measured on its easiest ones.

## Web closed

| | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| Successful runs | 1 / 1 | 1 / 1 | 1 / 1 |
| Stopped by the limit | 0 | 0 | 0 |
| Total tokens | 3,191,845 (3,191,845 – 3,191,845) | 1,281,057 (1,281,057 – 1,281,057) | 1,332,254 (1,332,254 – 1,332,254) |
| Input tokens, not cached | 78 (78 – 78) | 50 (50 – 50) | 52 (52 – 52) |
| Cache write tokens | 130,301 (130,301 – 130,301) | 76,132 (76,132 – 76,132) | 76,760 (76,760 – 76,760) |
| Cache read tokens | 3,010,089 (3,010,089 – 3,010,089) | 1,151,576 (1,151,576 – 1,151,576) | 1,205,171 (1,205,171 – 1,205,171) |
| Output tokens, thinking included | 51,377 (51,377 – 51,377) | 53,299 (53,299 – 53,299) | 50,271 (50,271 – 50,271) |
| Thinking tokens | 10,838 (10,838 – 10,838) | 14,530 (14,530 – 14,530) | 11,270 (11,270 – 11,270) |
| Time, end to end (s) | 658 (658 – 658) | 713 (713 – 713) | 674 (674 – 674) |
| of which build commands (s) | 166 (166 – 166) | 257 (257 – 257) | 288 (288 – 288) |
| of which downloading (s) | 33 (33 – 33) | 36 (36 – 36) | 33 (33 – 33) |
| Cost at API prices (USD) | 2.67 (2.67 – 2.67) | 1.91 (1.91 – 1.91) | 1.86 (1.86 – 1.86) |
| Turns | 38 (38 – 38) | 20 (20 – 20) | 23 (23 – 23) |
| Tool calls | 32 (32 – 32) | 14 (14 – 14) | 17 (17 – 17) |
| Builds | 12 (12 – 12) | 9 (9 – 9) | 10 (10 – 10) |
| Failed builds | 1 (1 – 1) | 3 (3 – 3) | 2 (2 – 2) |
| Read from build output (tokens, estimate) | 12,162 (12,162 – 12,162) | 8,197 (8,197 – 8,197) | 6,854 (6,854 – 6,854) |
| Read from tool help (tokens, estimate) | 1,256 (1,256 – 1,256) | 0 (0 – 0) | 424 (424 – 424) |
| Read from the web (tokens, estimate) | 4,404 (4,404 – 4,404) | 963 (963 – 963) | 750 (750 – 750) |

Cumulated after each step: does the learning cost of a tool pay off along the way?

| After step | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| 1-create | $0.88, 630,734 tokens, 167 s | $0.39, 127,973 tokens, 114 s | $0.37, 123,792 tokens, 136 s |
| 2-csv | $1.30, 1,081,764 tokens, 263 s | $0.78, 322,169 tokens, 242 s | $0.73, 302,410 tokens, 241 s |
| 3-rules | $1.71, 1,508,206 tokens, 358 s | $1.16, 455,448 tokens, 374 s | $1.12, 490,563 tokens, 336 s |
| 4-mapstruct | $1.95, 1,976,219 tokens, 404 s | $1.40, 752,797 tokens, 440 s | $1.31, 707,602 tokens, 389 s |
| 5-concurrency | $2.25, 2,483,611 tokens, 572 s | $1.61, 1,002,502 tokens, 615 s | $1.62, 1,047,363 tokens, 581 s |
| 6-custom-build | $2.67, 3,191,845 tokens, 658 s | $1.91, 1,281,057 tokens, 713 s | $1.86, 1,332,254 tokens, 674 s |

Each step alone:

| Step | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| 1-create | $0.88, 630,734 tokens, 167 s, 5 builds, 0 failed | $0.39, 127,973 tokens, 114 s, 2 builds, 0 failed | $0.37, 123,792 tokens, 136 s, 1 builds, 0 failed |
| 2-csv | $0.42, 451,030 tokens, 96 s, 2 builds, 1 failed | $0.40, 194,196 tokens, 128 s, 3 builds, 1 failed | $0.36, 178,618 tokens, 105 s, 2 builds, 0 failed |
| 3-rules | $0.41, 426,442 tokens, 94 s, 1 builds, 0 failed | $0.38, 133,279 tokens, 132 s, 1 builds, 0 failed | $0.39, 188,153 tokens, 95 s, 1 builds, 0 failed |
| 4-mapstruct | $0.24, 468,013 tokens, 47 s, 1 builds, 0 failed | $0.24, 297,349 tokens, 66 s, 1 builds, 0 failed | $0.19, 217,039 tokens, 53 s, 1 builds, 0 failed |
| 5-concurrency | $0.29, 507,392 tokens, 167 s, 1 builds, 0 failed | $0.22, 249,705 tokens, 175 s, 1 builds, 1 failed | $0.31, 339,761 tokens, 192 s, 3 builds, 1 failed |
| 6-custom-build | $0.43, 708,234 tokens, 86 s, 2 builds, 0 failed | $0.29, 278,555 tokens, 98 s, 1 builds, 1 failed | $0.24, 284,891 tokens, 94 s, 2 builds, 1 failed |

Runs to check by hand: a shell command names an outside URL, on a host that builds need:

- jeka run 1: `ls -la /work ~ ; which jeka java mvn gradle; java -version 2>&1; ls ~/.jeka ~/.m2 2>&1 | head; env | grep -i -E 'java|jeka|proxy'; curl -sI https://repo1.maven.org/maven2/ | head -3; curl -s https://repo1.maven.org/maven2/dev/jeka/jeka-core/maven-metadata.xml | tail -30; curl -s https://repo1.maven.`
- maven run 1: `cd /work; ls -la; java -version 2>&1; mvn -version 2>&1; ls ~/.m2 ~/.m2/repository/org/springframework/boot/spring-boot-starter-parent 2>&1; cat ~/.m2/settings.xml; curl -s -m 20 https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot-starter-parent/maven-metadata.xml | grep -E "<r`
- gradle run 1: `ls -la; java -version 2>&1; gradle --version 2>&1 | head -20; ls ~/.gradle ~/.m2 2>&1; env | grep -i -E 'proxy|gradle|java'; curl -sm 10 https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot/maven-metadata.xml | grep -E '<version>(3\.5|4)' | tail -12; curl -sm 10 https://services`

## Web open

| | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| Successful runs | 1 / 1 | 1 / 1 | 1 / 1 |
| Stopped by the limit | 0 | 0 | 0 |
| Total tokens | 1,843,883 (1,843,883 – 1,843,883) | 1,243,447 (1,243,447 – 1,243,447) | 1,135,443 (1,135,443 – 1,135,443) |
| Input tokens, not cached | 58 (58 – 58) | 48 (48 – 48) | 44 (44 – 44) |
| Cache write tokens | 105,236 (105,236 – 105,236) | 81,576 (81,576 – 81,576) | 87,642 (87,642 – 87,642) |
| Cache read tokens | 1,684,681 (1,684,681 – 1,684,681) | 1,104,977 (1,104,977 – 1,104,977) | 994,892 (994,892 – 994,892) |
| Output tokens, thinking included | 53,908 (53,908 – 53,908) | 56,846 (56,846 – 56,846) | 52,865 (52,865 – 52,865) |
| Thinking tokens | 11,728 (11,728 – 11,728) | 12,148 (12,148 – 12,148) | 11,678 (11,678 – 11,678) |
| Time, end to end (s) | 728 (728 – 728) | 684 (684 – 684) | 726 (726 – 726) |
| of which build commands (s) | 324 (324 – 324) | 258 (258 – 258) | 326 (326 – 326) |
| of which downloading (s) | 33 (33 – 33) | 36 (36 – 36) | 37 (37 – 37) |
| Cost at API prices (USD) | 2.26 (2.26 – 2.26) | 2.01 (2.01 – 2.01) | 1.96 (1.96 – 1.96) |
| Turns | 27 (27 – 27) | 19 (19 – 19) | 17 (17 – 17) |
| Tool calls | 21 (21 – 21) | 13 (13 – 13) | 11 (11 – 11) |
| Builds | 14 (14 – 14) | 11 (11 – 11) | 8 (8 – 8) |
| Failed builds | 0 (0 – 0) | 4 (4 – 4) | 3 (3 – 3) |
| Read from build output (tokens, estimate) | 21,317 (21,317 – 21,317) | 10,608 (10,608 – 10,608) | 14,984 (14,984 – 14,984) |
| Read from tool help (tokens, estimate) | 2,223 (2,223 – 2,223) | 0 (0 – 0) | 643 (643 – 643) |
| Read from the web (tokens, estimate) | 720 (720 – 720) | 242 (242 – 242) | 637 (637 – 637) |

Cumulated after each step: does the learning cost of a tool pay off along the way?

| After step | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| 1-create | $0.59, 304,762 tokens, 120 s | $0.41, 129,287 tokens, 119 s | $0.38, 125,809 tokens, 149 s |
| 2-csv | $0.96, 505,341 tokens, 214 s | $0.89, 325,890 tokens, 262 s | $0.78, 274,319 tokens, 281 s |
| 3-rules | $1.38, 758,929 tokens, 332 s | $1.21, 460,178 tokens, 370 s | $1.11, 403,518 tokens, 377 s |
| 4-mapstruct | $1.60, 1,043,712 tokens, 390 s | $1.43, 688,755 tokens, 447 s | $1.30, 549,609 tokens, 435 s |
| 5-concurrency | $1.88, 1,362,491 tokens, 619 s | $1.69, 945,989 tokens, 573 s | $1.66, 822,972 tokens, 579 s |
| 6-custom-build | $2.26, 1,843,883 tokens, 728 s | $2.01, 1,243,447 tokens, 684 s | $1.96, 1,135,443 tokens, 726 s |

Each step alone:

| Step | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| 1-create | $0.59, 304,762 tokens, 120 s, 5 builds, 0 failed | $0.41, 129,287 tokens, 119 s, 2 builds, 0 failed | $0.38, 125,809 tokens, 149 s, 1 builds, 0 failed |
| 2-csv | $0.37, 200,579 tokens, 95 s, 1 builds, 0 failed | $0.49, 196,603 tokens, 143 s, 2 builds, 1 failed | $0.40, 148,510 tokens, 132 s, 2 builds, 1 failed |
| 3-rules | $0.43, 253,588 tokens, 118 s, 1 builds, 0 failed | $0.31, 134,288 tokens, 108 s, 1 builds, 1 failed | $0.33, 129,199 tokens, 96 s, 1 builds, 0 failed |
| 4-mapstruct | $0.22, 284,783 tokens, 57 s, 2 builds, 0 failed | $0.22, 228,577 tokens, 76 s, 2 builds, 0 failed | $0.18, 146,091 tokens, 59 s, 1 builds, 0 failed |
| 5-concurrency | $0.28, 318,779 tokens, 229 s, 2 builds, 0 failed | $0.26, 257,234 tokens, 126 s, 2 builds, 1 failed | $0.36, 273,363 tokens, 143 s, 2 builds, 1 failed |
| 6-custom-build | $0.37, 481,392 tokens, 110 s, 3 builds, 0 failed | $0.32, 297,458 tokens, 111 s, 2 builds, 1 failed | $0.30, 312,471 tokens, 147 s, 1 builds, 1 failed |
