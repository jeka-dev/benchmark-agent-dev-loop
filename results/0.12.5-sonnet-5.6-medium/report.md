# Campaign 0.12.5-sonnet-5.6-medium

- Model: `claude-sonnet-5-6`, effort `medium`; Claude Code 2.1.355
- Tools: JeKa 0.12.5, Maven 3.9.16, Gradle 9.9.4; Java 21
- Runs from 2027-01-02T02:43:19+00:00 to 2027-01-02T04:31:38+00:00
- Limit per run: 45 min, 8,000,000 tokens

One run is one session: 1-create, then 2-csv, then 3-rules, then 4-mapstruct, then 5-concurrency, then 6-custom-build, then 7-codegen, then 8-signature. 
Median (min – max) over the **successful** runs. A run succeeds when, after every step, the agent's tests pass and the external acceptance test passes, within the limit. Read the success rate first: a tool with failed runs is measured on its easiest ones.

## Web closed

| | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| Successful runs | 5 / 5 | 5 / 5 | 5 / 5 |
| Stopped by the limit | 0 | 0 | 0 |
| Total tokens | 2,774,667 (2,253,925 – 3,350,815) | 2,439,112 (2,144,361 – 2,708,845) | 1,940,816 (1,742,316 – 2,402,409) |
| Input tokens, not cached | 86 (84 – 96) | 80 (78 – 86) | 72 (70 – 78) |
| Cache write tokens | 100,671 (88,042 – 111,032) | 97,517 (80,835 – 101,050) | 82,621 (80,312 – 96,050) |
| Cache read tokens | 2,618,334 (2,116,358 – 3,180,758) | 2,275,847 (1,999,695 – 2,541,763) | 1,805,086 (1,605,548 – 2,243,023) |
| Output tokens, thinking included | 54,026 (49,441 – 58,929) | 63,848 (57,468 – 65,946) | 56,244 (53,039 – 63,260) |
| Thinking tokens | 11,452 (10,991 – 12,175) | 14,386 (13,336 – 14,665) | 11,193 (10,851 – 13,490) |
| Time, end to end (s) | 689 (556 – 786) | 780 (690 – 811) | 641 (594 – 995) |
| of which build commands (s) | 292 (165 – 432) | 371 (312 – 418) | 284 (235 – 635) |
| of which downloading (s) | 29 (26 – 31) | 42 (41 – 52) | 43 (39 – 49) |
| Cost at API prices (USD) | 1.22 (1.06 – 1.35) | 1.26 (1.12 – 1.32) | 1.07 (1.04 – 1.24) |
| Turns | 47 (35 – 78) | 42 (35 – 61) | 41 (29 – 50) |
| Tool calls | 39 (27 – 70) | 34 (27 – 53) | 33 (21 – 42) |
| Builds | 16 (14 – 17) | 15 (12 – 15) | 11 (10 – 16) |
| Failed builds | 5 (2 – 8) | 3 (1 – 6) | 4 (2 – 7) |
| Read from build output (tokens, estimate) | 7,850 (6,599 – 10,778) | 7,084 (6,389 – 7,291) | 5,473 (4,378 – 7,722) |
| Read from tool help (tokens, estimate) | 7,457 (6,526 – 8,899) | 0 (0 – 559) | 314 (168 – 346) |
| Read from the web (tokens, estimate) | 1,010 (309 – 1,660) | 1,453 (503 – 2,705) | 1,798 (794 – 5,959) |

Cumulated after each step: does the learning cost of a tool pay off along the way?

| After step | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| 1-create | $0.18, 224,268 tokens, 76 s | $0.16, 144,333 tokens, 74 s | $0.16, 140,998 tokens, 92 s |
| 2-csv | $0.32, 487,613 tokens, 150 s | $0.38, 372,298 tokens, 172 s | $0.35, 347,619 tokens, 173 s |
| 3-rules | $0.54, 660,730 tokens, 227 s | $0.54, 603,643 tokens, 245 s | $0.49, 523,052 tokens, 294 s |
| 4-mapstruct | $0.64, 927,523 tokens, 257 s | $0.63, 804,039 tokens, 280 s | $0.56, 717,133 tokens, 332 s |
| 5-concurrency | $0.71, 1,252,100 tokens, 397 s | $0.71, 1,023,510 tokens, 392 s | $0.64, 918,693 tokens, 410 s |
| 6-custom-build | $0.86, 1,534,372 tokens, 460 s | $0.85, 1,385,286 tokens, 467 s | $0.73, 1,097,462 tokens, 460 s |
| 7-codegen | $1.03, 2,062,845 tokens, 573 s | $1.09, 1,979,180 tokens, 645 s | $0.92, 1,538,885 tokens, 577 s |
| 8-signature | $1.22, 2,774,667 tokens, 689 s | $1.26, 2,439,112 tokens, 780 s | $1.07, 1,940,816 tokens, 641 s |

Each step alone:

| Step | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| 1-create | $0.18, 224,268 tokens, 76 s, 3 builds, 0 failed | $0.16, 144,333 tokens, 74 s, 2 builds, 1 failed | $0.16, 140,998 tokens, 92 s, 1 builds, 0 failed |
| 2-csv | $0.16, 236,322 tokens, 66 s, 2 builds, 1 failed | $0.19, 227,875 tokens, 96 s, 2 builds, 0 failed | $0.19, 207,731 tokens, 82 s, 2 builds, 1 failed |
| 3-rules | $0.17, 254,977 tokens, 77 s, 2 builds, 0 failed | $0.17, 191,465 tokens, 73 s, 1 builds, 0 failed | $0.16, 175,433 tokens, 93 s, 2 builds, 0 failed |
| 4-mapstruct | $0.09, 311,414 tokens, 37 s, 1 builds, 0 failed | $0.07, 218,244 tokens, 35 s, 1 builds, 0 failed | $0.08, 195,298 tokens, 39 s, 1 builds, 0 failed |
| 5-concurrency | $0.08, 255,374 tokens, 143 s, 2 builds, 0 failed | $0.08, 218,301 tokens, 117 s, 1 builds, 0 failed | $0.08, 215,713 tokens, 88 s, 1 builds, 0 failed |
| 6-custom-build | $0.15, 348,061 tokens, 60 s, 2 builds, 1 failed | $0.13, 265,197 tokens, 82 s, 1 builds, 1 failed | $0.09, 231,931 tokens, 50 s, 1 builds, 1 failed |
| 7-codegen | $0.18, 528,473 tokens, 106 s, 2 builds, 1 failed | $0.23, 606,645 tokens, 152 s, 3 builds, 0 failed | $0.20, 451,712 tokens, 125 s, 2 builds, 1 failed |
| 8-signature | $0.17, 547,069 tokens, 91 s, 3 builds, 2 failed | $0.17, 459,932 tokens, 121 s, 2 builds, 1 failed | $0.14, 401,931 tokens, 83 s, 1 builds, 1 failed |

Runs to check by hand: a shell command names an outside URL, on a host that builds need:

- jeka run 1: `cat > jeka.project.deps <<'E'`
- jeka run 2: `cat > jeka.project.deps <<'EOF'`
- jeka run 3: `cat > jeka.project.deps <<'EOF'`
- jeka run 4: `cd /work`
- jeka run 5: `cat > jeka.project.deps <<'E'`
- maven run 1: `curl -s https://repo1.maven.org/maven2/org/springframework/boot/spring-boot-starter-parent/maven-metadata.xml | tail -30`
- maven run 2: `curl -s https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot-starter-parent/maven-metadata.xml | grep -E '<version>(3\.5|4\.)' | grep -v -E 'M|RC|SNAP' | tail -8`
- maven run 3: `curl -s -m 20 https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot-starter-parent/maven-metadata.xml | tail -30`
- maven run 4: `cd /work; curl -s -m 20 https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot-starter-parent/maven-metadata.xml | grep -E '<version>(3\.5|4\.)[0-9.]*</version>|<release>' | tail -15; ls ~/.m2 2>/dev/null; cat ~/.m2/settings.xml 2>/dev/null`
- maven run 5: `curl -s https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot-starter-parent/maven-metadata.xml | grep -E '<version>(3\.5|4\.)[^<]*</version>|<release>' | tail -15`
- gradle run 1: `curl -sS https://repo1.maven.org/maven2/org/springframework/boot/spring-boot-gradle-plugin/maven-metadata.xml | grep -E '<(latest|release)>|<version>(4|3\.5)\.' | tail -25`
- gradle run 2: `curl -s -m 20 https://repo1.maven.org/maven2/org/springframework/boot/spring-boot/maven-metadata.xml | tail -30; curl -s -m 20 https://plugins.gradle.org/m2/org/springframework/boot/org.springframework.boot.gradle.plugin/maven-metadata.xml | tail -12`
- gradle run 3: `curl -s -m 30 https://repo1.maven.org/maven2/org/springframework/boot/spring-boot-gradle-plugin/maven-metadata.xml | grep -E '<(latest|release|version)>' | grep -vE 'M[0-9]|RC|SNAPSHOT' | tail -8; curl -s -m 30 https://plugins.gradle.org/m2/io/spring/dependency-management/io.spring.dependency-manage`
- gradle run 4: `for a in org/springframework/boot/spring-boot-gradle-plugin; do curl -sS --max-time 30 https://repo1.maven.org/maven2/$a/maven-metadata.xml | tail -30; done; env | grep -i -E 'proxy|maven|gradle' `
- gradle run 5: `for p in org/springframework/boot/spring-boot io/spring/gradle/dependency-management-plugin; do echo "== $p"; curl -s https://repo1.maven.org/maven2/$p/maven-metadata.xml | grep -E '<(latest|release)>|<version>' | tail -15; done; curl -s https://plugins.gradle.org/m2/org/springframework/boot/org.spr`
