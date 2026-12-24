# Campaign pilot-sonnet-5.6-medium

- Model: `claude-sonnet-5-6`, effort `medium`; Claude Code 2.1.355
- Tools: JeKa 0.12.4 (built from commit 63918fe5), Maven 3.9.16, Gradle 9.9.4, Gradle 8.10 8.10.2; Java 21
- Runs from 2026-12-24T10:32:59+00:00 to 2026-12-24T10:42:30+00:00
- Limit per run: 45 min, 8,000,000 tokens

One run is one session: 1-create, then 2-csv, then 3-rules, then 4-mapstruct, then 5-concurrency, then 6-custom-build, then 7-codegen, then 8-signature. 
Median (min – max) over the **successful** runs. A run succeeds when, after every step, the agent's tests pass and the external acceptance test passes, within the limit. Read the success rate first: a tool with failed runs is measured on its easiest ones.

## Web closed

| | JeKa | Maven | Gradle | Gradle 8.10 |
|---|---:|---:|---:|---:|
| Successful runs | 1 / 1 | 1 / 1 | 1 / 1 | 1 / 1 |
| Stopped by the limit | 0 | 0 | 0 | 0 |
| Total tokens | 3,387,683 (3,387,683 – 3,387,683) | 2,337,618 (2,337,618 – 2,337,618) | 2,602,821 (2,602,821 – 2,602,821) | 2,100,287 (2,100,287 – 2,100,287) |
| Input tokens, not cached | 102 (102 – 102) | 78 (78 – 78) | 84 (84 – 84) | 78 (78 – 78) |
| Cache write tokens | 105,498 (105,498 – 105,498) | 104,170 (104,170 – 104,170) | 100,723 (100,723 – 100,723) | 86,539 (86,539 – 86,539) |
| Cache read tokens | 3,224,976 (3,224,976 – 3,224,976) | 2,174,501 (2,174,501 – 2,174,501) | 2,439,260 (2,439,260 – 2,439,260) | 1,959,217 (1,959,217 – 1,959,217) |
| Output tokens, thinking included | 57,107 (57,107 – 57,107) | 58,869 (58,869 – 58,869) | 62,754 (62,754 – 62,754) | 54,453 (54,453 – 54,453) |
| Thinking tokens | 12,313 (12,313 – 12,313) | 13,721 (13,721 – 13,721) | 14,880 (14,880 – 14,880) | 10,909 (10,909 – 10,909) |
| Time, end to end (s) | 1,361 (1,361 – 1,361) | 849 (849 – 849) | 847 (847 – 847) | 1,074 (1,074 – 1,074) |
| of which build commands (s) | 1,005 (1,005 – 1,005) | 463 (463 – 463) | 418 (418 – 418) | 754 (754 – 754) |
| of which downloading (s) | 29 (29 – 29) | 51 (51 – 51) | 51 (51 – 51) | 49 (49 – 49) |
| Cost at API prices (USD) | 1.32 (1.32 – 1.32) | 1.22 (1.22 – 1.22) | 1.27 (1.27 – 1.27) | 1.09 (1.09 – 1.09) |
| Turns | 44 (44 – 44) | 41 (41 – 41) | 68 (68 – 68) | 37 (37 – 37) |
| Tool calls | 36 (36 – 36) | 33 (33 – 33) | 60 (60 – 60) | 29 (29 – 29) |
| Builds | 24 (24 – 24) | 11 (11 – 11) | 11 (11 – 11) | 14 (14 – 14) |
| Failed builds | 0 (0 – 0) | 4 (4 – 4) | 4 (4 – 4) | 2 (2 – 2) |
| Read from build output (tokens, estimate) | 22,633 (22,633 – 22,633) | 10,364 (10,364 – 10,364) | 6,220 (6,220 – 6,220) | 6,184 (6,184 – 6,184) |
| Read from tool help (tokens, estimate) | 1,172 (1,172 – 1,172) | 153 (153 – 153) | 320 (320 – 320) | 343 (343 – 343) |
| Read from the web (tokens, estimate) | 889 (889 – 889) | 2,406 (2,406 – 2,406) | 2,257 (2,257 – 2,257) | 945 (945 – 945) |

Cumulated after each step: does the learning cost of a tool pay off along the way?

| After step | JeKa | Maven | Gradle | Gradle 8.10 |
|---|---:|---:|---:|---:|
| 1-create | $0.25, 326,835 tokens, 92 s | $0.18, 144,668 tokens, 82 s | $0.16, 143,123 tokens, 105 s | $0.17, 166,425 tokens, 139 s |
| 2-csv | $0.43, 627,524 tokens, 176 s | $0.33, 361,861 tokens, 213 s | $0.36, 367,087 tokens, 210 s | $0.34, 331,904 tokens, 260 s |
| 3-rules | $0.59, 991,025 tokens, 270 s | $0.50, 544,784 tokens, 278 s | $0.57, 692,499 tokens, 291 s | $0.50, 564,961 tokens, 334 s |
| 4-mapstruct | $0.71, 1,472,341 tokens, 921 s | $0.60, 759,850 tokens, 333 s | $0.65, 917,386 tokens, 325 s | $0.59, 767,191 tokens, 391 s |
| 5-concurrency | $0.81, 1,821,615 tokens, 1,050 s | $0.68, 997,626 tokens, 492 s | $0.77, 1,253,706 tokens, 474 s | $0.67, 991,921 tokens, 639 s |
| 6-custom-build | $0.96, 2,215,188 tokens, 1,133 s | $0.80, 1,256,057 tokens, 559 s | $0.90, 1,618,567 tokens, 562 s | $0.76, 1,235,148 tokens, 724 s |
| 7-codegen | $1.15, 2,771,023 tokens, 1,267 s | $1.07, 1,982,304 tokens, 761 s | $1.13, 2,247,312 tokens, 746 s | $0.92, 1,592,112 tokens, 936 s |
| 8-signature | $1.32, 3,387,683 tokens, 1,361 s | $1.22, 2,337,618 tokens, 849 s | $1.27, 2,602,821 tokens, 847 s | $1.09, 2,100,287 tokens, 1,074 s |

Each step alone:

| Step | JeKa | Maven | Gradle | Gradle 8.10 |
|---|---:|---:|---:|---:|
| 1-create | $0.25, 326,835 tokens, 92 s, 5 builds, 0 failed | $0.18, 144,668 tokens, 82 s, 1 builds, 0 failed | $0.16, 143,123 tokens, 105 s, 1 builds, 0 failed | $0.17, 166,425 tokens, 139 s, 2 builds, 0 failed |
| 2-csv | $0.18, 300,689 tokens, 84 s, 2 builds, 0 failed | $0.16, 217,193 tokens, 131 s, 2 builds, 1 failed | $0.20, 223,964 tokens, 105 s, 2 builds, 1 failed | $0.16, 165,479 tokens, 121 s, 2 builds, 0 failed |
| 3-rules | $0.16, 363,501 tokens, 94 s, 3 builds, 0 failed | $0.17, 182,923 tokens, 66 s, 1 builds, 0 failed | $0.21, 325,412 tokens, 81 s, 1 builds, 0 failed | $0.16, 233,057 tokens, 75 s, 1 builds, 0 failed |
| 4-mapstruct | $0.13, 481,316 tokens, 650 s, 2 builds, 0 failed | $0.09, 215,066 tokens, 55 s, 1 builds, 0 failed | $0.08, 224,887 tokens, 34 s, 1 builds, 0 failed | $0.09, 202,230 tokens, 56 s, 1 builds, 0 failed |
| 5-concurrency | $0.10, 349,274 tokens, 130 s, 3 builds, 0 failed | $0.08, 237,776 tokens, 159 s, 1 builds, 0 failed | $0.11, 336,320 tokens, 149 s, 3 builds, 2 failed | $0.08, 224,730 tokens, 248 s, 2 builds, 0 failed |
| 6-custom-build | $0.15, 393,573 tokens, 82 s, 3 builds, 0 failed | $0.12, 258,431 tokens, 67 s, 1 builds, 1 failed | $0.13, 364,861 tokens, 88 s, 1 builds, 1 failed | $0.09, 243,227 tokens, 85 s, 2 builds, 1 failed |
| 7-codegen | $0.19, 555,835 tokens, 134 s, 3 builds, 0 failed | $0.27, 726,247 tokens, 202 s, 3 builds, 1 failed | $0.24, 628,745 tokens, 184 s, 2 builds, 0 failed | $0.16, 356,964 tokens, 211 s, 1 builds, 0 failed |
| 8-signature | $0.16, 616,660 tokens, 94 s, 3 builds, 0 failed | $0.15, 355,314 tokens, 88 s, 1 builds, 1 failed | $0.14, 355,509 tokens, 101 s, 0 builds, 0 failed | $0.16, 508,175 tokens, 138 s, 3 builds, 1 failed |

Runs to check by hand: a shell command names an outside URL, on a host that builds need:

- jeka run 1: `rm -r jeka-src src/main/java/app src/test/java/app`
- maven run 1: `curl -s https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot-starter-parent/maven-metadata.xml | tail -30; cat ~/.m2/settings.xml 2>/dev/null`
- gradle run 1: `curl -sS -m 30 https://repo1.maven.org/maven2/org/springframework/boot/spring-boot-gradle-plugin/maven-metadata.xml | tail -40`
- gradle8 run 1: `cd /tmp; for a in org/springframework/boot/spring-boot-gradle-plugin io/spring/gradle/dependency-management-plugin; do echo "== $a"; curl -sS https://repo1.maven.org/maven2/$a/maven-metadata.xml | grep -E '<version>(3\.[45]|4\.|1\.1)' | tail -15; done; curl -sSI https://plugins.gradle.org/m2/ | head`
