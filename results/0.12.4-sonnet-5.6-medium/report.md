# Campaign 0.12.4-sonnet-5.6-medium

- Model: `claude-sonnet-5-6`, effort `medium`; Claude Code 2.1.355
- Tools: JeKa 0.12.4, Maven 3.9.16, Gradle 9.9.4; Java 21
- Runs from 2026-12-25T15:15:39+00:00 to 2026-12-25T16:11:03+00:00
- Limit per run: 45 min, 8,000,000 tokens

One run is one session: 1-create, then 2-csv, then 3-rules, then 4-mapstruct, then 5-concurrency, then 6-custom-build, then 7-codegen, then 8-signature. 
Median (min – max) over the **successful** runs. A run succeeds when, after every step, the agent's tests pass and the external acceptance test passes, within the limit. Read the success rate first: a tool with failed runs is measured on its easiest ones.

## Web closed

| | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| Successful runs | 5 / 5 | 4 / 5 | 5 / 5 |
| Stopped by the limit | 0 | 0 | 0 |
| Total tokens | 2,660,846 (2,077,594 – 2,789,260) | 2,440,782 (2,226,884 – 2,513,058) | 2,199,671 (2,030,244 – 2,811,244) |
| Input tokens, not cached | 84 (80 – 88) | 76 (72 – 82) | 82 (78 – 86) |
| Cache write tokens | 92,424 (81,219 – 107,143) | 100,114 (96,821 – 101,195) | 91,050 (77,911 – 108,305) |
| Cache read tokens | 2,511,006 (1,946,978 – 2,630,225) | 2,278,592 (2,066,644 – 2,346,750) | 2,050,466 (1,889,801 – 2,635,518) |
| Output tokens, thinking included | 54,122 (49,317 – 57,547) | 62,700 (61,393 – 65,587) | 58,077 (55,897 – 67,337) |
| Thinking tokens | 11,735 (9,334 – 12,767) | 14,394 (12,417 – 15,850) | 12,266 (11,576 – 14,021) |
| Time, end to end (s) | 608 (521 – 931) | 765 (705 – 790) | 789 (638 – 1,214) |
| of which build commands (s) | 244 (195 – 598) | 401 (238 – 414) | 369 (284 – 848) |
| of which downloading (s) | 28 (26 – 31) | 43 (39 – 50) | 49 (41 – 58) |
| Cost at API prices (USD) | 1.16 (1.01 – 1.24) | 1.25 (1.23 – 1.29) | 1.15 (1.07 – 1.37) |
| Turns | 37 (33 – 56) | 50 (38 – 56) | 48 (32 – 58) |
| Tool calls | 29 (25 – 48) | 42 (30 – 48) | 40 (24 – 50) |
| Builds | 17 (14 – 22) | 13 (11 – 15) | 14 (11 – 15) |
| Failed builds | 2 (1 – 4) | 4 (2 – 6) | 5 (3 – 6) |
| Read from build output (tokens, estimate) | 14,159 (12,634 – 18,216) | 9,158 (7,971 – 9,919) | 5,587 (4,906 – 7,932) |
| Read from tool help (tokens, estimate) | 128 (107 – 1,276) | 0 (0 – 153) | 302 (239 – 616) |
| Read from the web (tokens, estimate) | 606 (268 – 2,235) | 1,408 (463 – 4,905) | 1,611 (228 – 2,857) |

Cumulated after each step: does the learning cost of a tool pay off along the way?

| After step | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| 1-create | $0.17, 203,394 tokens, 74 s | $0.18, 151,020 tokens, 76 s | $0.15, 143,091 tokens, 88 s |
| 2-csv | $0.33, 417,126 tokens, 143 s | $0.38, 381,247 tokens, 166 s | $0.32, 354,911 tokens, 169 s |
| 3-rules | $0.47, 613,666 tokens, 211 s | $0.53, 538,988 tokens, 234 s | $0.50, 612,795 tokens, 268 s |
| 4-mapstruct | $0.56, 871,668 tokens, 248 s | $0.64, 777,124 tokens, 273 s | $0.59, 818,233 tokens, 308 s |
| 5-concurrency | $0.64, 1,082,851 tokens, 361 s | $0.72, 1,046,566 tokens, 364 s | $0.68, 1,048,043 tokens, 461 s |
| 6-custom-build | $0.78, 1,429,717 tokens, 417 s | $0.85, 1,354,640 tokens, 437 s | $0.77, 1,296,971 tokens, 515 s |
| 7-codegen | $1.00, 2,071,818 tokens, 534 s | $1.07, 1,971,246 tokens, 634 s | $1.01, 1,872,955 tokens, 714 s |
| 8-signature | $1.16, 2,660,846 tokens, 608 s | $1.25, 2,440,782 tokens, 765 s | $1.15, 2,199,671 tokens, 789 s |

Each step alone:

| Step | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| 1-create | $0.17, 203,394 tokens, 74 s, 4 builds, 0 failed | $0.18, 151,020 tokens, 76 s, 2 builds, 1 failed | $0.15, 143,091 tokens, 88 s, 1 builds, 0 failed |
| 2-csv | $0.16, 226,106 tokens, 69 s, 2 builds, 0 failed | $0.20, 233,553 tokens, 86 s, 2 builds, 0 failed | $0.16, 214,743 tokens, 84 s, 2 builds, 0 failed |
| 3-rules | $0.15, 191,028 tokens, 75 s, 1 builds, 0 failed | $0.16, 160,100 tokens, 64 s, 1 builds, 0 failed | $0.20, 259,321 tokens, 96 s, 2 builds, 1 failed |
| 4-mapstruct | $0.09, 269,432 tokens, 36 s, 1 builds, 0 failed | $0.09, 229,856 tokens, 45 s, 1 builds, 0 failed | $0.08, 227,855 tokens, 42 s, 1 builds, 0 failed |
| 5-concurrency | $0.08, 212,333 tokens, 95 s, 1 builds, 0 failed | $0.09, 281,542 tokens, 85 s, 2 builds, 0 failed | $0.08, 230,413 tokens, 118 s, 1 builds, 1 failed |
| 6-custom-build | $0.14, 340,726 tokens, 61 s, 3 builds, 0 failed | $0.13, 276,153 tokens, 69 s, 1 builds, 1 failed | $0.10, 264,741 tokens, 55 s, 2 builds, 1 failed |
| 7-codegen | $0.21, 592,170 tokens, 96 s, 3 builds, 1 failed | $0.24, 634,940 tokens, 171 s, 3 builds, 0 failed | $0.24, 535,777 tokens, 172 s, 3 builds, 1 failed |
| 8-signature | $0.15, 479,362 tokens, 76 s, 2 builds, 0 failed | $0.17, 469,088 tokens, 136 s, 2 builds, 1 failed | $0.14, 341,872 tokens, 80 s, 1 builds, 0 failed |

Failed runs:

- maven run 5, step 7-codegen: a genre added to the file is built in

Runs to check by hand: a shell command names an outside URL, on a host that builds need:

- jeka run 1: `cat > jeka.project.deps <<'EOF'`
- jeka run 2: `cd /work; curl -s https://repo1.maven.org/maven2/org/apache/commons/commons-csv/maven-metadata.xml | tail -12; cat jeka.project.deps; cat src/main/java/com/example/library/{LibraryController,LibraryService}.java`
- jeka run 3: `cd /work`
- jeka run 4: `cd /work`
- jeka run 5: `cat > jeka.project.deps <<'E'`
- maven run 1: `curl -s -m 30 https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot-starter-parent/maven-metadata.xml | grep -E '<version>(3\.5|4\.)' | grep -vE 'M|RC|SNAP' | tail -15`
- maven run 2: `curl -s -m 30 https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot-starter-parent/maven-metadata.xml | tail -30; cat ~/.m2/settings.xml 2>/dev/null`
- maven run 3: `curl -s https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot-starter-parent/maven-metadata.xml | tail -30`
- maven run 4: `curl -s https://repo1.maven.org/maven2/org/springframework/boot/spring-boot-starter-parent/maven-metadata.xml | grep -E '<version>(3\.5|4\.)[0-9.]*</version>|<release>' | tail -15`
- maven run 5: `curl -s https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot-starter-parent/maven-metadata.xml | grep -E '<(release|version)>' | grep -vE 'M[0-9]|RC' | tail -12`
- gradle run 1: `cd /work; ls -la; java -version 2>&1; which gradle; gradle -v 2>&1 | head; ls ~/.gradle ~/.m2 2>/dev/null; curl -sS -m 15 https://services.gradle.org/versions/current; curl -sS -m 15 https://repo1.maven.org/maven2/org/springframework/boot/spring-boot-gradle-plugin/maven-metadata.xml | tail -30`
- gradle run 2: `curl -s https://repo1.maven.org/maven2/org/springframework/boot/spring-boot/maven-metadata.xml | tail -40`
- gradle run 3: `cd /tmp; curl -sm 20 https://repo1.maven.org/maven2/org/springframework/boot/spring-boot-gradle-plugin/maven-metadata.xml | tail -30`
- gradle run 4: `curl -s -m 30 https://repo1.maven.org/maven2/org/springframework/boot/spring-boot-gradle-plugin/maven-metadata.xml | tail -30; env | grep -i -E 'proxy|maven|gradle' `
- gradle run 5: `curl -s -m 30 https://repo1.maven.org/maven2/org/springframework/boot/spring-boot/maven-metadata.xml | tail -30; curl -s -m 30 https://plugins.gradle.org/m2/io/spring/dependency-management/io.spring.dependency-management.gradle.plugin/maven-metadata.xml | tail -8`
