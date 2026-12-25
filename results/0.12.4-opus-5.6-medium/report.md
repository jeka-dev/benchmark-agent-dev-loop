# Campaign 0.12.4-opus-5.6-medium

- Model: `claude-opus-5-6`, effort `medium`; Claude Code 2.1.355
- Tools: JeKa 0.12.4, Maven 3.9.16, Gradle 9.9.4; Java 21
- Runs from 2026-12-25T14:15:47+00:00 to 2026-12-25T15:04:14+00:00
- Limit per run: 45 min, 8,000,000 tokens

One run is one session: 1-create, then 2-csv, then 3-rules, then 4-mapstruct, then 5-concurrency, then 6-custom-build, then 7-codegen, then 8-signature. 
Median (min – max) over the **successful** runs. A run succeeds when, after every step, the agent's tests pass and the external acceptance test passes, within the limit. Read the success rate first: a tool with failed runs is measured on its easiest ones.

## Web closed

| | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| Successful runs | 5 / 5 | 5 / 5 | 5 / 5 |
| Stopped by the limit | 0 | 0 | 0 |
| Total tokens | 2,252,598 (2,153,142 – 2,800,819) | 1,759,212 (1,587,221 – 2,082,563) | 1,606,748 (1,516,395 – 1,644,629) |
| Input tokens, not cached | 74 (72 – 82) | 62 (62 – 70) | 62 (58 – 62) |
| Cache write tokens | 111,187 (103,286 – 120,593) | 92,674 (88,243 – 102,495) | 90,381 (84,442 – 99,815) |
| Cache read tokens | 2,095,677 (1,990,886 – 2,632,537) | 1,590,070 (1,442,887 – 1,926,467) | 1,466,830 (1,368,189 – 1,479,621) |
| Output tokens, thinking included | 53,561 (52,245 – 59,889) | 60,684 (56,029 – 66,585) | 57,767 (55,414 – 65,133) |
| Thinking tokens | 8,743 (7,247 – 9,859) | 13,605 (10,227 – 14,037) | 11,298 (10,861 – 11,414) |
| Time, end to end (s) | 639 (579 – 714) | 803 (700 – 1,056) | 715 (679 – 766) |
| of which build commands (s) | 216 (177 – 294) | 287 (259 – 590) | 292 (252 – 301) |
| of which downloading (s) | 31 (29 – 34) | 44 (37 – 66) | 42 (38 – 45) |
| Cost at API prices (USD) | 2.42 (2.32 – 2.60) | 2.36 (2.12 – 2.47) | 2.15 (2.08 – 2.40) |
| Turns | 32 (31 – 36) | 25 (24 – 28) | 24 (23 – 24) |
| Tool calls | 24 (23 – 28) | 17 (16 – 20) | 16 (15 – 16) |
| Builds | 15 (15 – 18) | 11 (10 – 14) | 11 (10 – 12) |
| Failed builds | 3 (1 – 4) | 4 (2 – 8) | 4 (2 – 5) |
| Read from build output (tokens, estimate) | 19,904 (19,707 – 23,349) | 9,641 (9,230 – 13,175) | 9,986 (9,920 – 13,398) |
| Read from tool help (tokens, estimate) | 1,944 (801 – 4,714) | 454 (0 – 536) | 756 (604 – 816) |
| Read from the web (tokens, estimate) | 5,049 (266 – 6,672) | 3,057 (389 – 3,281) | 1,710 (722 – 2,633) |

Cumulated after each step: does the learning cost of a tool pay off along the way?

| After step | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| 1-create | $0.42, 225,887 tokens, 92 s | $0.33, 88,295 tokens, 97 s | $0.32, 120,916 tokens, 109 s |
| 2-csv | $0.71, 385,319 tokens, 170 s | $0.68, 227,412 tokens, 205 s | $0.61, 250,662 tokens, 192 s |
| 3-rules | $0.96, 517,450 tokens, 234 s | $0.91, 348,103 tokens, 279 s | $0.88, 359,321 tokens, 261 s |
| 4-mapstruct | $1.14, 738,327 tokens, 278 s | $1.04, 480,212 tokens, 334 s | $0.99, 479,328 tokens, 297 s |
| 5-concurrency | $1.37, 989,099 tokens, 400 s | $1.29, 723,306 tokens, 485 s | $1.17, 629,296 tokens, 400 s |
| 6-custom-build | $1.69, 1,274,469 tokens, 458 s | $1.54, 990,676 tokens, 551 s | $1.37, 856,152 tokens, 464 s |
| 7-codegen | $2.10, 1,834,572 tokens, 564 s | $2.04, 1,413,301 tokens, 686 s | $1.80, 1,265,806 tokens, 608 s |
| 8-signature | $2.42, 2,252,598 tokens, 639 s | $2.36, 1,759,212 tokens, 803 s | $2.15, 1,606,748 tokens, 715 s |

Each step alone:

| Step | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| 1-create | $0.42, 225,887 tokens, 92 s, 4 builds, 0 failed | $0.33, 88,295 tokens, 97 s, 1 builds, 1 failed | $0.32, 120,916 tokens, 109 s, 1 builds, 0 failed |
| 2-csv | $0.28, 162,150 tokens, 77 s, 2 builds, 1 failed | $0.33, 140,585 tokens, 108 s, 2 builds, 1 failed | $0.32, 131,684 tokens, 92 s, 2 builds, 1 failed |
| 3-rules | $0.26, 132,131 tokens, 68 s, 1 builds, 0 failed | $0.27, 115,933 tokens, 74 s, 1 builds, 0 failed | $0.26, 110,708 tokens, 69 s, 1 builds, 0 failed |
| 4-mapstruct | $0.19, 220,877 tokens, 46 s, 2 builds, 0 failed | $0.12, 127,382 tokens, 42 s, 1 builds, 0 failed | $0.13, 121,281 tokens, 35 s, 1 builds, 0 failed |
| 5-concurrency | $0.23, 250,772 tokens, 103 s, 2 builds, 1 failed | $0.24, 217,893 tokens, 151 s, 2 builds, 1 failed | $0.20, 198,797 tokens, 103 s, 2 builds, 1 failed |
| 6-custom-build | $0.28, 285,370 tokens, 59 s, 2 builds, 1 failed | $0.24, 244,367 tokens, 75 s, 1 builds, 0 failed | $0.21, 154,359 tokens, 70 s, 1 builds, 1 failed |
| 7-codegen | $0.41, 560,103 tokens, 106 s, 2 builds, 0 failed | $0.42, 478,343 tokens, 144 s, 2 builds, 0 failed | $0.40, 350,253 tokens, 137 s, 2 builds, 0 failed |
| 8-signature | $0.33, 411,903 tokens, 76 s, 2 builds, 0 failed | $0.33, 345,911 tokens, 124 s, 1 builds, 0 failed | $0.37, 348,805 tokens, 107 s, 1 builds, 1 failed |

Runs to check by hand: a shell command names an outside URL, on a host that builds need:

- jeka run 1: `ls -la /work ~ ~/.jeka 2>&1 | head -60; which java jeka mvn gradle; java -version 2>&1; jeka --version 2>&1 | head -30; env | grep -i -E 'proxy|java|jeka'; curl -sI -m 10 https://repo1.maven.org/maven2/ | head -3; curl -s -m 10 https://repo1.maven.org/maven2/dev/jeka/jeka-core/maven-metadata.xml | t`
- jeka run 2: `ls -la /work ~ ~/.jeka 2>&1; which jeka java mvn; java -version 2>&1; env | grep -i -E 'jeka|java|proxy'; curl -s https://repo1.maven.org/maven2/dev/jeka/jeka-core/maven-metadata.xml | tail -30; curl -s https://repo1.maven.org/maven2/org/springframework/boot/spring-boot-dependencies/maven-metadata.x`
- jeka run 3: `cd /work; ls -la; java -version 2>&1; which jeka mvn gradle; ls ~/.jeka ~/.m2 2>&1 | head; env | grep -i -E 'proxy|jeka|java'; curl -s https://repo1.maven.org/maven2/dev/jeka/jeka-core/maven-metadata.xml | tail -30; curl -s https://repo1.maven.org/maven2/dev/jeka/springboot-plugin/maven-metadata.xml`
- jeka run 4: `cd /work; ls -la; java -version 2>&1; which jeka mvn; ls ~/.jeka ~/.m2 2>&1 | head -30; curl -s https://repo1.maven.org/maven2/dev/jeka/jeka-core/maven-metadata.xml | tail -30; curl -s https://repo1.maven.org/maven2/dev/jeka/springboot-plugin/maven-metadata.xml | tail -8; curl -s https://repo1.maven`
- jeka run 5: `cd /work; ls -la; java -version 2>&1; which jeka mvn gradle jbang; ls ~/.jeka ~/.m2 2>&1 | head -30; env | grep -i -E 'proxy|jeka|java'; curl -s https://repo1.maven.org/maven2/dev/jeka/jeka-core/maven-metadata.xml | tail -25; curl -s https://repo1.maven.org/maven2/dev/jeka/springboot-plugin/maven-me`
- maven run 1: `cd /work; ls -la; java -version 2>&1; mvn -v; ls ~/.m2 ~/.m2/repository/org/springframework/boot/spring-boot-starter-parent ~/.m2/repository/org/springframework/boot 2>&1 | head -60; cat ~/.m2/settings.xml; curl -s -m 20 https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot-start`
- maven run 2: `cd /work; ls -la; java -version 2>&1; mvn -version 2>&1; ls ~/.m2 ~/.m2/repository/org/springframework/boot/spring-boot-starter-parent 2>&1; cat ~/.m2/settings.xml; curl -sm 20 https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot-starter-parent/maven-metadata.xml | grep -E "<rel`
- maven run 3: `cd /work; ls -la; java -version 2>&1; mvn -v 2>&1; ls ~/.m2 ~/.m2/repository/org/springframework/boot/spring-boot-starter-parent 2>&1; cat ~/.m2/settings.xml; curl -sm 15 https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot-starter-parent/maven-metadata.xml | grep -E '<release>|`
- maven run 4: `cd /work; ls -la; java -version 2>&1; mvn -v; ls ~/.m2 ~/.m2/repository/org/springframework/boot/spring-boot-starter-parent 2>&1; cat ~/.m2/settings.xml; curl -sm 10 https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot/maven-metadata.xml | grep -E '<version>(3\.5|4)' | tail -30`
- maven run 5: `cd /work; ls -la; java -version 2>&1; mvn -v 2>&1; cat ~/.m2/settings.xml; ls ~/.m2/repository/org/springframework/boot/spring-boot-starter-parent; curl -s -m 20 https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot-starter-parent/maven-metadata.xml | grep -E "<version>[34]" | gr`
- gradle run 1: `cd /work; ls -la; java -version 2>&1; gradle --version 2>&1; ls ~/.gradle ~/.m2 2>&1; env | grep -i -E 'proxy|java|gradle'; curl -sm 20 https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot/maven-metadata.xml | grep -E '<version>(3\.5|4)' | tail -30; curl -sm 20 https://services.`
- gradle run 2: `cd /work; ls -la; java -version 2>&1; gradle --version 2>&1; ls ~/.gradle ~/.m2 2>&1; env | grep -i proxy; curl -s -m 10 https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot/maven-metadata.xml | grep -v -e '-' | tail -30; curl -s -m 10 https://services.gradle.org/versions/curren`
- gradle run 3: `cd /work; ls -la; java -version 2>&1; gradle --version 2>&1; ls ~/.gradle ~/.m2 2>&1; env | grep -i -E 'proxy|gradle|java'; curl -sm 20 https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot/maven-metadata.xml | grep -E '<version>(3\.5|4)' | tail -30; curl -sm 10 https://services.`
- gradle run 4: `cd /work; ls -la; java -version 2>&1; gradle --version; ls ~/.gradle ~/.m2; env | grep -i -E 'proxy|gradle|java'; curl -sm 20 https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot/maven-metadata.xml | grep -E '<version>(3\.5|4)' | tail -30; curl -sm 20 https://services.gradle.org`
- gradle run 5: `cd /work; ls -la; java -version 2>&1; gradle --version 2>&1; ls ~/.gradle ~/.m2 2>&1; env | grep -i -E 'proxy|java|gradle'; curl -s -m 15 https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot/maven-metadata.xml | grep -E '<release>|<version>(3\.5|4)' | tail -30`
