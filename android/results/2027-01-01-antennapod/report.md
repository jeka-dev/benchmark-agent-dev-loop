# Campaign 2027-01-01-antennapod

- Model: `claude-opus-5-6`, effort `medium`; Claude Code 2.1.355
- Tools: JeKa 0.12.5 (built from commit 15dca93b), Gradle 9.3.1; Java 21
- Runs from 2027-01-01T09:28:56+00:00 to 2027-01-01T12:58:45+00:00
- Limit per run: 180 min, 20,000,000 tokens

One run is one session: 1-dates, then 2-okhttp, then 3-sleep-timer, then 4-queue-order, then 5-episode-links. 
Median (min – max) over the **successful** runs. A run succeeds when, after every step, the agent's tests pass and the external acceptance test passes, within the limit. Read the success rate first: a tool with failed runs is measured on its easiest ones.

## Web closed

| | JeKa | Gradle |
|---|---:|---:|
| Successful runs | 5 / 5 | 5 / 5 |
| Stopped by the limit | 0 | 0 |
| Total tokens | 5,230,700 (4,709,853 – 6,575,484) | 3,338,885 (2,506,566 – 4,774,043) |
| Input tokens, not cached | 92 (84 – 100) | 68 (60 – 82) |
| Cache write tokens | 258,486 (247,869 – 272,718) | 233,146 (198,437 – 274,394) |
| Cache read tokens | 4,913,408 (4,400,025 – 6,240,668) | 3,068,783 (2,258,378 – 4,438,165) |
| Output tokens, thinking included | 59,032 (57,763 – 61,998) | 50,906 (49,691 – 61,402) |
| Thinking tokens | 20,153 (19,085 – 21,039) | 16,490 (15,105 – 18,696) |
| Time, end to end (s) | 994 (924 – 1,212) | 1,024 (965 – 1,152) |
| of which build commands (s) | 586 (463 – 718) | 661 (570 – 691) |
| of which downloading (s) | 69 (59 – 99) | 19 (13 – 45) |
| Cost at API prices (USD) | 4.23 (4.10 – 4.67) | 3.41 (3.03 – 4.31) |
| Turns | 60 (50 – 63) | 40 (37 – 54) |
| Tool calls | 55 (45 – 58) | 35 (32 – 49) |
| Builds | 21 (18 – 22) | 12 (9 – 17) |
| Failed builds | 4 (2 – 6) | 4 (0 – 6) |
| Read from build output (tokens, estimate) | 24,261 (22,073 – 25,954) | 12,817 (10,221 – 13,600) |
| Read from tool help (tokens, estimate) | 3,349 (0 – 4,054) | 0 (0 – 3,141) |
| Read from the web (tokens, estimate) | 1,069 (0 – 8,076) | 2,367 (0 – 5,970) |

Cumulated after each step: does the learning cost of a tool pay off along the way?

| After step | JeKa | Gradle |
|---|---:|---:|
| 1-dates | $0.46, 252,613 tokens, 120 s | $0.41, 217,358 tokens, 119 s |
| 2-okhttp | $1.11, 965,965 tokens, 460 s | $0.85, 607,840 tokens, 494 s |
| 3-sleep-timer | $1.73, 1,964,845 tokens, 536 s | $1.09, 955,064 tokens, 553 s |
| 4-queue-order | $2.44, 3,108,664 tokens, 681 s | $1.89, 1,719,838 tokens, 690 s |
| 5-episode-links | $4.23, 5,230,700 tokens, 994 s | $3.41, 3,338,885 tokens, 1,024 s |

Each step alone:

| Step | JeKa | Gradle |
|---|---:|---:|
| 1-dates | $0.46, 252,613 tokens, 120 s, 3 builds, 0 failed | $0.41, 217,358 tokens, 119 s, 2 builds, 1 failed |
| 2-okhttp | $0.65, 752,820 tokens, 326 s, 8 builds, 2 failed | $0.45, 390,482 tokens, 374 s, 5 builds, 1 failed |
| 3-sleep-timer | $0.27, 442,823 tokens, 73 s, 1 builds, 0 failed | $0.23, 347,224 tokens, 60 s, 1 builds, 1 failed |
| 4-queue-order | $0.71, 911,984 tokens, 121 s, 2 builds, 1 failed | $0.73, 764,774 tokens, 131 s, 2 builds, 1 failed |
| 5-episode-links | $1.82, 2,449,400 tokens, 318 s, 3 builds, 0 failed | $1.50, 1,434,180 tokens, 390 s, 2 builds, 0 failed |

Runs to check by hand: a shell command names an outside URL, on a host that builds need:

- jeka run 1: `cd /tmp/p; for a in okhttp okhttp-jvm okhttp-android okhttp-urlconnection okhttp-java-net-cookiejar okhttp-bom mockwebserver; do echo "== $a"; curl -sf https://repo1.maven.org/maven2/com/squareup/okhttp3/$a/5.4.0/$a-5.4.0.pom | grep -E "artifactId|version|scope|packaging|type" | tr -d '\n '; echo; d`
- jeka run 2: `for a in okhttp okhttp-jvm okhttp-android okhttp-urlconnection mockwebserver mockwebserver3 okhttp-java-net-cookiejar logging-interceptor; do echo "$a $(curl -s -o /dev/null -w '%{http_code}' https://repo1.maven.org/maven2/com/squareup/okhttp3/$a/5.4.0/$a-5.4.0.pom)"; done; curl -s https://repo1.mav`
- jeka run 3: `cd /work; cat net/common/src/main/java/de/danoeh/antennapod/net/common/*Client.java net/ssl/src/main/java/de/danoeh/antennapod/net/ssl/SslClientSetup.java; grep -rnE "JavaNetCookieJar|JavaNetAuth|okhttp3\.internal|RequestBody.create|\.body\(\)|MediaType" --include=*.java . ; for v in okhttp okhttp-j`
- jeka run 4: `cd /work; sed -i -E 's/^(com\.squareup\.okhttp3:[a-z-]+):4\.12\.0/\1:5.4.0/' $(git ls-files | grep 'jeka.project.deps'); git diff --stat; (cd app; jeka project: depTree 2>&1 | grep -iE 'okhttp|okio|error|exception' | sort | uniq -c | head -40)`
- jeka run 5: `for a in okhttp okhttp-jvm okhttp-android okhttp-urlconnection okhttp-java-net-cookiejar mockwebserver mockwebserver3 okhttp-bom; do echo "$a $(curl -s -o /dev/null -w '%{http_code}' https://repo1.maven.org/maven2/com/squareup/okhttp3/$a/5.4.0/$a-5.4.0.pom)"; done; for a in okhttp okhttp-android okh`
- gradle run 1: `cd /work; ./gradlew :app:dependencies --configuration freeDebugRuntimeClasspath 2>&1 | grep -iE "okhttp|okio|kotlin-stdlib:|urlconnection" | sort | uniq -c; for m in okhttp okhttp-bom okhttp-urlconnection mockwebserver mockwebserver3; do echo $m; curl -s -m 20 https://repo1.maven.org/maven2/com/squa`
- gradle run 2: `cd /work; grep -rhE "import (static )?(okhttp3|okio)" --include=*.java . | sort | uniq -c; for v in okhttp okhttp-jvm okhttp-android okhttp-urlconnection okhttp-java-net-cookiejar mockwebserver mockwebserver3; do echo "$v $(curl -s -m 20 -o /dev/null -w '%{http_code}' https://repo.maven.apache.org/m`
- gradle run 3: `cd /work; (./gradlew :app:dependencies --configuration freeDebugRuntimeClasspath > /tmp/x/deps0 2>&1); grep -nE "okhttp|okio|kotlin-stdlib" /tmp/x/deps0 | sort -k2 | head -60; for a in okhttp okhttp-bom mockwebserver mockwebserver3 okhttp-urlconnection okhttp-java-net-cookiejar; do echo "$a: $(curl `
- gradle run 4: `cd /tmp; for a in okhttp okhttp-jvm okhttp-android okhttp-urlconnection mockwebserver mockwebserver3 okhttp-bom; do echo "$a $(curl -s -o /dev/null -w '%{http_code}' https://repo1.maven.org/maven2/com/squareup/okhttp3/$a/5.4.0/$a-5.4.0.pom)"; done; curl -s https://raw.githubusercontent.com/square/ok`
- gradle run 5: `cd /work; ./gradlew :app:dependencies --configuration freeDebugRuntimeClasspath 2>&1 | grep -iE "okhttp|okio|kotlin-stdlib" | sort | uniq -c | head -40; for v in okhttp okhttp-jvm okhttp-android okhttp-urlconnection okhttp-java-net-cookiejar mockwebserver mockwebserver3; do echo "$v $(curl -s -o /de`
