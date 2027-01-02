# Campaign 0.12.5-opus-5.6-medium

- Model: `claude-opus-5-6`, effort `medium`; Claude Code 2.1.355
- Tools: JeKa 0.12.5, Maven 3.9.16, Gradle 9.9.4; Java 21
- Runs from 2027-01-02T00:33:16+00:00 to 2027-01-02T02:21:22+00:00
- Limit per run: 45 min, 8,000,000 tokens

One run is one session: 1-create, then 2-csv, then 3-rules, then 4-mapstruct, then 5-concurrency, then 6-custom-build, then 7-codegen, then 8-signature. 
Median (min – max) over the **successful** runs. A run succeeds when, after every step, the agent's tests pass and the external acceptance test passes, within the limit. Read the success rate first: a tool with failed runs is measured on its easiest ones.

## Web closed

| | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| Successful runs | 5 / 5 | 5 / 5 | 5 / 5 |
| Stopped by the limit | 0 | 0 | 0 |
| Total tokens | 2,117,644 (1,983,298 – 3,288,911) | 1,751,048 (1,449,672 – 1,978,015) | 1,645,630 (1,573,538 – 2,262,903) |
| Input tokens, not cached | 74 (64 – 90) | 64 (56 – 64) | 64 (62 – 70) |
| Cache write tokens | 116,537 (96,082 – 129,184) | 93,013 (86,223 – 108,491) | 88,164 (84,641 – 106,037) |
| Cache read tokens | 1,952,538 (1,796,195 – 3,094,767) | 1,604,957 (1,292,737 – 1,801,897) | 1,499,535 (1,432,555 – 2,090,433) |
| Output tokens, thinking included | 57,369 (50,731 – 64,870) | 63,866 (59,804 – 67,563) | 58,783 (56,280 – 66,363) |
| Thinking tokens | 9,681 (7,728 – 10,851) | 12,929 (12,652 – 14,568) | 11,368 (10,109 – 12,475) |
| Time, end to end (s) | 626 (625 – 814) | 758 (663 – 849) | 730 (684 – 856) |
| of which build commands (s) | 223 (181 – 317) | 289 (204 – 356) | 261 (253 – 416) |
| of which downloading (s) | 31 (28 – 39) | 42 (39 – 51) | 41 (36 – 50) |
| Cost at API prices (USD) | 2.51 (2.17 – 2.95) | 2.28 (2.21 – 2.58) | 2.16 (2.09 – 2.59) |
| Turns | 33 (27 – 41) | 25 (21 – 25) | 25 (24 – 29) |
| Tool calls | 25 (19 – 33) | 17 (13 – 17) | 17 (16 – 21) |
| Builds | 12 (11 – 14) | 11 (10 – 12) | 12 (11 – 14) |
| Failed builds | 4 (2 – 5) | 4 (2 – 5) | 5 (3 – 7) |
| Read from build output (tokens, estimate) | 11,966 (8,328 – 14,821) | 10,664 (8,049 – 13,354) | 10,999 (8,869 – 13,381) |
| Read from tool help (tokens, estimate) | 9,538 (7,804 – 11,785) | 270 (0 – 454) | 610 (419 – 816) |
| Read from the web (tokens, estimate) | 6,702 (3,509 – 7,093) | 2,801 (0 – 5,138) | 1,454 (0 – 3,173) |

Cumulated after each step: does the learning cost of a tool pay off along the way?

| After step | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| 1-create | $0.43, 238,034 tokens, 100 s | $0.33, 110,105 tokens, 95 s | $0.33, 121,661 tokens, 108 s |
| 2-csv | $0.78, 411,184 tokens, 215 s | $0.75, 225,755 tokens, 205 s | $0.59, 249,142 tokens, 178 s |
| 3-rules | $1.02, 551,328 tokens, 282 s | $1.03, 367,008 tokens, 276 s | $0.86, 376,859 tokens, 259 s |
| 4-mapstruct | $1.20, 763,087 tokens, 320 s | $1.16, 495,536 tokens, 318 s | $0.98, 510,276 tokens, 293 s |
| 5-concurrency | $1.45, 1,017,312 tokens, 415 s | $1.32, 647,178 tokens, 419 s | $1.18, 672,730 tokens, 399 s |
| 6-custom-build | $1.71, 1,305,651 tokens, 466 s | $1.51, 872,155 tokens, 482 s | $1.40, 897,760 tokens, 494 s |
| 7-codegen | $2.14, 1,743,744 tokens, 552 s | $1.96, 1,250,690 tokens, 644 s | $1.79, 1,235,350 tokens, 606 s |
| 8-signature | $2.51, 2,117,644 tokens, 626 s | $2.28, 1,751,048 tokens, 758 s | $2.16, 1,645,630 tokens, 730 s |

Each step alone:

| Step | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| 1-create | $0.43, 238,034 tokens, 100 s, 3 builds, 0 failed | $0.33, 110,105 tokens, 95 s, 1 builds, 0 failed | $0.33, 121,661 tokens, 108 s, 1 builds, 0 failed |
| 2-csv | $0.32, 173,150 tokens, 111 s, 2 builds, 1 failed | $0.43, 138,020 tokens, 110 s, 2 builds, 1 failed | $0.26, 127,924 tokens, 72 s, 2 builds, 1 failed |
| 3-rules | $0.25, 140,144 tokens, 68 s, 1 builds, 0 failed | $0.28, 117,230 tokens, 74 s, 1 builds, 0 failed | $0.27, 113,814 tokens, 73 s, 1 builds, 0 failed |
| 4-mapstruct | $0.17, 222,057 tokens, 43 s, 1 builds, 0 failed | $0.13, 128,528 tokens, 42 s, 1 builds, 0 failed | $0.12, 118,519 tokens, 34 s, 1 builds, 0 failed |
| 5-concurrency | $0.23, 254,225 tokens, 96 s, 1 builds, 1 failed | $0.21, 152,501 tokens, 88 s, 1 builds, 1 failed | $0.23, 198,128 tokens, 107 s, 2 builds, 1 failed |
| 6-custom-build | $0.30, 299,871 tokens, 60 s, 1 builds, 1 failed | $0.23, 224,977 tokens, 66 s, 1 builds, 1 failed | $0.22, 222,712 tokens, 78 s, 1 builds, 1 failed |
| 7-codegen | $0.41, 438,093 tokens, 113 s, 2 builds, 1 failed | $0.45, 458,904 tokens, 165 s, 2 builds, 0 failed | $0.37, 349,935 tokens, 127 s, 2 builds, 1 failed |
| 8-signature | $0.35, 456,274 tokens, 81 s, 1 builds, 0 failed | $0.36, 346,078 tokens, 103 s, 1 builds, 1 failed | $0.43, 411,009 tokens, 112 s, 2 builds, 1 failed |

Runs to check by hand: a shell command names an outside URL, on a host that builds need:

- jeka run 1: `cd /work; ls -la; which jeka java mvn; java -version 2>&1; ls ~/.jeka ~/.m2 2>&1 | head; env | grep -i -E 'jeka|java|proxy'; curl -s https://repo1.maven.org/maven2/dev/jeka/jeka-core/maven-metadata.xml | tail -30; curl -s https://repo1.maven.org/maven2/dev/jeka/springboot-plugin/maven-metadata.xml |`
- jeka run 2: `cd /work; ls -la; which jeka java mvn; java -version 2>&1; ls ~/.jeka ~/.m2 2>&1 | head; env | grep -i -E "jeka|java|proxy"; curl -s https://repo1.maven.org/maven2/dev/jeka/jeka-core/maven-metadata.xml | tail -30; curl -s https://repo1.maven.org/maven2/dev/jeka/springboot-plugin/maven-metadata.xml |`
- jeka run 3: `cd /work; ls -la; which jeka java mvn; java -version 2>&1; ls -la ~/.jeka ~/.m2 2>&1 | head -30; env | grep -i -E "jeka|java|proxy"; curl -sS https://repo1.maven.org/maven2/dev/jeka/jeka-core/maven-metadata.xml | tail -15; curl -sS https://repo1.maven.org/maven2/dev/jeka/springboot-plugin/maven-meta`
- jeka run 4: `cd /work; ls -la; which jeka java mvn; java -version 2>&1; ls -la ~/.jeka ~/.m2 2>&1 | head -30; env | grep -i -E "jeka|java|proxy"; curl -sI https://repo1.maven.org/maven2/ | head -3; curl -s https://repo1.maven.org/maven2/dev/jeka/jeka-core/maven-metadata.xml | tail -25; curl -s https://repo1.mave`
- jeka run 5: `cd /work; ls -la; java -version 2>&1; which jeka mvn gradle; ls ~/.jeka ~/.m2 2>&1 | head; env | grep -i -E 'jeka|proxy|java'; curl -s https://repo1.maven.org/maven2/dev/jeka/jeka-core/maven-metadata.xml | tail -30; curl -s https://repo1.maven.org/maven2/org/springframework/boot/spring-boot-dependen`
- maven run 1: `cd /work; ls -la; java -version 2>&1; mvn -v; ls ~/.m2 ~/.m2/repository/org/springframework/boot/spring-boot-starter-parent 2>&1; cat ~/.m2/settings.xml; curl -s -m 10 https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot-starter-parent/maven-metadata.xml | grep -E '<(release|lat`
- maven run 2: `ls -la; java -version 2>&1; mvn -version 2>&1; ls ~/.m2 ~/.m2/repository/org/springframework/boot/spring-boot-starter-parent 2>&1; cat ~/.m2/settings.xml; curl -s -m 10 https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot-starter-parent/maven-metadata.xml | grep -E "<version>(3\`
- maven run 3: `cd /work; ls -la; java -version 2>&1; mvn -version 2>&1 | head -3; ls ~/.m2 ~/.m2/repository/org/springframework/boot/spring-boot-starter-parent 2>&1; cat ~/.m2/settings.xml; curl -sm 20 https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot-starter-parent/maven-metadata.xml | gre`
- maven run 4: `cd /work; ls -la; java -version 2>&1; mvn -v; cat ~/.m2/settings.xml; ls ~/.m2/repository/org/springframework/boot/spring-boot-starter-parent; curl -s -m 20 https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot-starter-parent/maven-metadata.xml | grep -E '<(release|latest|version`
- maven run 5: `ls -la /work; java -version 2>&1; mvn -v 2>&1; cat ~/.m2/settings.xml; ls ~/.m2/repository/org/springframework/boot/spring-boot-starter-parent; curl -s -m 20 https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot-starter-parent/maven-metadata.xml | grep -v -- '-' | tail -30`
- gradle run 1: `ls -la; java -version 2>&1; gradle --version 2>&1; ls ~/.gradle ~/.m2 2>&1; env | grep -i proxy; curl -s -m 10 https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot/maven-metadata.xml | grep -E 'release|<version>(3\.5|4)' | tail -30; curl -sm 10 https://services.gradle.org/versio`
- gradle run 2: `cd /work; ls -la; java -version 2>&1; gradle --version 2>&1 | head -20; ls ~/.gradle ~/.m2 2>&1; env | grep -i -E 'proxy|java|gradle'; curl -s -m 20 https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot/maven-metadata.xml | grep -E '<version>(3\.5|4)' | grep -v -E 'M|RC' | tail -`
- gradle run 3: `ls -la; java -version 2>&1; gradle --version; ls ~/.gradle ~/.m2 2>&1; env | grep -i proxy; curl -s -m 20 https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot/maven-metadata.xml | grep -E '<version>' | tail -8; curl -s -m 20 https://services.gradle.org/versions/current | head -5`
- gradle run 4: `ls -la; java -version 2>&1; gradle --version 2>&1; ls ~/.gradle ~/.m2 2>&1; env | grep -i -E 'proxy|gradle|java'; curl -s -m 10 https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot/maven-metadata.xml | grep -E '<version>(3\.5|4)' | grep -v -E 'M|RC' | tail -30`
- gradle run 5: `ls -la /work; java -version 2>&1; gradle --version 2>&1; ls ~/.gradle ~/.m2 2>&1; env | grep -i -E 'proxy|java|gradle'; curl -sm 10 https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot/maven-metadata.xml | grep -E '<release>|<version>(3\.5|4)' | tail -30; curl -sm 10 https://ser`
