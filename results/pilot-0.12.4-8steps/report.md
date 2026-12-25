# Campaign pilot-0.12.4-8steps

- Model: `claude-opus-5-6`, effort `high`; Claude Code 2.1.355
- Tools: JeKa 0.12.4, Maven 3.9.16, Gradle 9.9.4; Java 21
- Runs from 2026-12-25T11:43:19+00:00 to 2026-12-25T11:58:08+00:00
- Limit per run: 45 min, 8,000,000 tokens

One run is one session: 1-create, then 2-csv, then 3-rules, then 4-mapstruct, then 5-concurrency, then 6-custom-build, then 7-codegen, then 8-signature. 
Median (min – max) over the **successful** runs. A run succeeds when, after every step, the agent's tests pass and the external acceptance test passes, within the limit. Read the success rate first: a tool with failed runs is measured on its easiest ones.

## Web closed

| | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| Successful runs | 1 / 1 | 1 / 1 | 1 / 1 |
| Stopped by the limit | 0 | 0 | 0 |
| Total tokens | 3,206,173 (3,206,173 – 3,206,173) | 1,913,372 (1,913,372 – 1,913,372) | 1,968,055 (1,968,055 – 1,968,055) |
| Input tokens, not cached | 86 (86 – 86) | 62 (62 – 62) | 64 (64 – 64) |
| Cache write tokens | 131,875 (131,875 – 131,875) | 110,763 (110,763 – 110,763) | 105,772 (105,772 – 105,772) |
| Cache read tokens | 3,009,701 (3,009,701 – 3,009,701) | 1,724,746 (1,724,746 – 1,724,746) | 1,791,927 (1,791,927 – 1,791,927) |
| Output tokens, thinking included | 64,511 (64,511 – 64,511) | 77,801 (77,801 – 77,801) | 70,292 (70,292 – 70,292) |
| Thinking tokens | 13,034 (13,034 – 13,034) | 19,162 (19,162 – 19,162) | 17,599 (17,599 – 17,599) |
| Time, end to end (s) | 716 (716 – 716) | 984 (984 – 984) | 754 (754 – 754) |
| of which build commands (s) | 155 (155 – 155) | 407 (407 – 407) | 231 (231 – 231) |
| of which downloading (s) | 31 (31 – 31) | 54 (54 – 54) | 41 (41 – 41) |
| Cost at API prices (USD) | 2.95 (2.95 – 2.95) | 2.79 (2.79 – 2.79) | 2.61 (2.61 – 2.61) |
| Turns | 40 (40 – 40) | 24 (24 – 24) | 25 (25 – 25) |
| Tool calls | 32 (32 – 32) | 16 (16 – 16) | 17 (17 – 17) |
| Builds | 14 (14 – 14) | 12 (12 – 12) | 13 (13 – 13) |
| Failed builds | 3 (3 – 3) | 6 (6 – 6) | 3 (3 – 3) |
| Read from build output (tokens, estimate) | 16,934 (16,934 – 16,934) | 10,730 (10,730 – 10,730) | 13,725 (13,725 – 13,725) |
| Read from tool help (tokens, estimate) | 3,690 (3,690 – 3,690) | 454 (454 – 454) | 757 (757 – 757) |
| Read from the web (tokens, estimate) | 4,813 (4,813 – 4,813) | 0 (0 – 0) | 0 (0 – 0) |

Cumulated after each step: does the learning cost of a tool pay off along the way?

| After step | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| 1-create | $0.53, 251,159 tokens, 111 s | $0.40, 127,389 tokens, 108 s | $0.37, 125,608 tokens, 116 s |
| 2-csv | $0.89, 493,039 tokens, 201 s | $0.87, 279,681 tokens, 230 s | $0.78, 269,897 tokens, 221 s |
| 3-rules | $1.29, 803,529 tokens, 293 s | $1.19, 410,629 tokens, 330 s | $1.08, 392,260 tokens, 299 s |
| 4-mapstruct | $1.51, 1,154,631 tokens, 335 s | $1.35, 554,828 tokens, 380 s | $1.22, 527,282 tokens, 336 s |
| 5-concurrency | $1.77, 1,545,399 tokens, 453 s | $1.58, 715,748 tokens, 536 s | $1.49, 759,580 tokens, 438 s |
| 6-custom-build | $2.08, 1,989,368 tokens, 509 s | $1.82, 895,279 tokens, 622 s | $1.74, 942,936 tokens, 522 s |
| 7-codegen | $2.56, 2,626,368 tokens, 628 s | $2.36, 1,421,143 tokens, 836 s | $2.17, 1,360,476 tokens, 648 s |
| 8-signature | $2.95, 3,206,173 tokens, 716 s | $2.79, 1,913,372 tokens, 984 s | $2.61, 1,968,055 tokens, 754 s |

Each step alone:

| Step | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| 1-create | $0.53, 251,159 tokens, 111 s, 4 builds, 0 failed | $0.40, 127,389 tokens, 108 s, 1 builds, 0 failed | $0.37, 125,608 tokens, 116 s, 1 builds, 0 failed |
| 2-csv | $0.37, 241,880 tokens, 90 s, 2 builds, 1 failed | $0.47, 152,292 tokens, 122 s, 2 builds, 1 failed | $0.41, 144,289 tokens, 105 s, 2 builds, 1 failed |
| 3-rules | $0.39, 310,490 tokens, 92 s, 1 builds, 0 failed | $0.32, 130,948 tokens, 100 s, 1 builds, 1 failed | $0.30, 122,363 tokens, 78 s, 1 builds, 0 failed |
| 4-mapstruct | $0.22, 351,102 tokens, 42 s, 1 builds, 0 failed | $0.16, 144,199 tokens, 50 s, 1 builds, 0 failed | $0.14, 135,022 tokens, 36 s, 1 builds, 0 failed |
| 5-concurrency | $0.26, 390,768 tokens, 118 s, 1 builds, 1 failed | $0.23, 160,920 tokens, 156 s, 1 builds, 1 failed | $0.27, 232,298 tokens, 102 s, 2 builds, 1 failed |
| 6-custom-build | $0.31, 443,969 tokens, 57 s, 2 builds, 1 failed | $0.25, 179,531 tokens, 86 s, 1 builds, 1 failed | $0.25, 183,356 tokens, 84 s, 1 builds, 1 failed |
| 7-codegen | $0.48, 637,000 tokens, 118 s, 2 builds, 0 failed | $0.54, 525,864 tokens, 214 s, 3 builds, 1 failed | $0.43, 417,540 tokens, 126 s, 2 builds, 0 failed |
| 8-signature | $0.39, 579,805 tokens, 88 s, 1 builds, 0 failed | $0.42, 492,229 tokens, 148 s, 2 builds, 1 failed | $0.44, 607,579 tokens, 106 s, 3 builds, 0 failed |

Runs to check by hand: a shell command names an outside URL, on a host that builds need:

- jeka run 1: `ls -la /work ~ ~/.jeka 2>&1; which java jeka mvn gradle jbang; java -version 2>&1; echo $JAVA_HOME; env | grep -i -E 'proxy|jeka|maven'; curl -sI -m 10 https://repo1.maven.org/maven2/dev/jeka/jeka-core/maven-metadata.xml | head -3; curl -s -m 10 https://repo1.maven.org/maven2/dev/jeka/jeka-core/mave`
- maven run 1: `cd /work; ls -la; java -version 2>&1; mvn -v; ls ~/.m2 ~/.m2/repository/org/springframework/boot/spring-boot-starter-parent 2>&1; cat ~/.m2/settings.xml; curl -s -m 15 https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot-starter-parent/maven-metadata.xml | grep -E '<version>(3\.`
- gradle run 1: `ls -la /work; java -version 2>&1; which -a java gradle mvn; gradle --version 2>&1 | head -20; ls ~/.gradle ~/.m2 /opt 2>&1; env | grep -i -E 'proxy|gradle|java'; curl -sS -m 15 https://repo1.maven.org/maven2/org/springframework/boot/spring-boot/maven-metadata.xml | tail -30; curl -sS -m 15 https://s`
