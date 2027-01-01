# Campaign 2027-01-01-antennapod

- Model: `claude-opus-5-6`, effort `medium`; Claude Code 2.1.355
- Tools: JeKa 0.12.5 (built from commit 15dca93b), Gradle 9.3.1; Java 21
- Runs from 2027-01-01T09:28:56+00:00 to 2027-01-01T09:46:48+00:00
- Limit per run: 180 min, 20,000,000 tokens

One run is one session: 1-dates, then 2-okhttp, then 3-sleep-timer, then 4-queue-order, then 5-episode-links. 
Median (min – max) over the **successful** runs. A run succeeds when, after every step, the agent's tests pass and the external acceptance test passes, within the limit. Read the success rate first: a tool with failed runs is measured on its easiest ones.

## Web closed

| | JeKa | Gradle |
|---|---:|---:|
| Successful runs | 1 / 1 | 1 / 1 |
| Stopped by the limit | 0 | 0 |
| Total tokens | 5,021,370 (5,021,370 – 5,021,370) | 4,774,043 (4,774,043 – 4,774,043) |
| Input tokens, not cached | 88 (88 – 88) | 82 (82 – 82) |
| Cache write tokens | 266,037 (266,037 – 266,037) | 274,394 (274,394 – 274,394) |
| Cache read tokens | 4,697,482 (4,697,482 – 4,697,482) | 4,438,165 (4,438,165 – 4,438,165) |
| Output tokens, thinking included | 57,763 (57,763 – 57,763) | 61,402 (61,402 – 61,402) |
| Thinking tokens | 19,085 (19,085 – 19,085) | 18,696 (18,696 – 18,696) |
| Time, end to end (s) | 924 (924 – 924) | 1,152 (1,152 – 1,152) |
| of which build commands (s) | 463 (463 – 463) | 661 (661 – 661) |
| of which downloading (s) | 59 (59 – 59) | 19 (19 – 19) |
| Cost at API prices (USD) | 4.22 (4.22 – 4.22) | 4.31 (4.31 – 4.31) |
| Turns | 50 (50 – 50) | 54 (54 – 54) |
| Tool calls | 45 (45 – 45) | 49 (49 – 49) |
| Builds | 18 (18 – 18) | 17 (17 – 17) |
| Failed builds | 4 (4 – 4) | 6 (6 – 6) |
| Read from build output (tokens, estimate) | 24,001 (24,001 – 24,001) | 13,366 (13,366 – 13,366) |
| Read from tool help (tokens, estimate) | 0 (0 – 0) | 0 (0 – 0) |
| Read from the web (tokens, estimate) | 3,377 (3,377 – 3,377) | 2,367 (2,367 – 2,367) |

Cumulated after each step: does the learning cost of a tool pay off along the way?

| After step | JeKa | Gradle |
|---|---:|---:|
| 1-dates | $0.59, 230,388 tokens, 98 s | $0.42, 271,410 tokens, 120 s |
| 2-okhttp | $1.56, 1,604,945 tokens, 460 s | $1.40, 1,466,883 tokens, 581 s |
| 3-sleep-timer | $1.77, 1,964,845 tokens, 514 s | $1.63, 1,828,037 tokens, 626 s |
| 4-queue-order | $2.53, 3,156,476 tokens, 626 s | $2.42, 2,786,073 tokens, 757 s |
| 5-episode-links | $4.22, 5,021,370 tokens, 924 s | $4.31, 4,774,043 tokens, 1,152 s |

Each step alone:

| Step | JeKa | Gradle |
|---|---:|---:|
| 1-dates | $0.59, 230,388 tokens, 98 s, 2 builds, 0 failed | $0.42, 271,410 tokens, 120 s, 3 builds, 2 failed |
| 2-okhttp | $0.96, 1,374,557 tokens, 363 s, 11 builds, 3 failed | $0.98, 1,195,473 tokens, 461 s, 10 builds, 3 failed |
| 3-sleep-timer | $0.21, 359,900 tokens, 53 s, 1 builds, 0 failed | $0.23, 361,154 tokens, 45 s, 1 builds, 1 failed |
| 4-queue-order | $0.76, 1,191,631 tokens, 113 s, 2 builds, 1 failed | $0.79, 958,036 tokens, 131 s, 1 builds, 0 failed |
| 5-episode-links | $1.69, 1,864,894 tokens, 298 s, 2 builds, 0 failed | $1.90, 1,987,970 tokens, 395 s, 2 builds, 0 failed |

Runs to check by hand: a shell command names an outside URL, on a host that builds need:

- jeka run 1: `cd /tmp/p; for a in okhttp okhttp-jvm okhttp-android okhttp-urlconnection okhttp-java-net-cookiejar okhttp-bom mockwebserver; do echo "== $a"; curl -sf https://repo1.maven.org/maven2/com/squareup/okhttp3/$a/5.4.0/$a-5.4.0.pom | grep -E "artifactId|version|scope|packaging|type" | tr -d '\n '; echo; d`
- gradle run 1: `cd /work; ./gradlew :app:dependencies --configuration freeDebugRuntimeClasspath 2>&1 | grep -iE "okhttp|okio|kotlin-stdlib:|urlconnection" | sort | uniq -c; for m in okhttp okhttp-bom okhttp-urlconnection mockwebserver mockwebserver3; do echo $m; curl -s -m 20 https://repo1.maven.org/maven2/com/squa`
