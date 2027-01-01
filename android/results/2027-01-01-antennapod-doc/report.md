# Campaign 2027-01-01-antennapod-doc

- Model: `claude-opus-5-6`, effort `medium`; Claude Code 2.1.355
- Tools: JeKa 0.12.5 (built from commit 13ee9959), Gradle 9.3.1; Java 21
- Runs from 2027-01-01T18:24:53+00:00 to 2027-01-01T18:29:39+00:00
- Limit per run: 180 min, 20,000,000 tokens

One run is one session: 1-dates, then 2-okhttp, then 3-sleep-timer, then 4-queue-order, then 5-episode-links. 
Median (min – max) over the **successful** runs. A run succeeds when, after every step, the agent's tests pass and the external acceptance test passes, within the limit. Read the success rate first: a tool with failed runs is measured on its easiest ones.

## Web closed

| | JeKa | Gradle |
|---|---:|---:|
| Successful runs | 3 / 4 | 0 / 0 |
| Stopped by the limit | 0 | 0 |
| Total tokens | 3,818,544 (3,613,128 – 4,340,368) | n/a |
| Input tokens, not cached | 72 (66 – 82) | n/a |
| Cache write tokens | 237,863 (234,970 – 240,611) | n/a |
| Cache read tokens | 3,529,865 (3,318,391 – 4,047,454) | n/a |
| Output tokens, thinking included | 54,060 (53,637 – 54,969) | n/a |
| Thinking tokens | 17,796 (17,794 – 18,194) | n/a |
| Time, end to end (s) | 865 (817 – 898) | n/a |
| of which build commands (s) | 428 (339 – 446) | n/a |
| of which downloading (s) | 78 (54 – 107) | n/a |
| Cost at API prices (USD) | 3.67 (3.66 – 3.81) | n/a |
| Turns | 43 (42 – 49) | n/a |
| Tool calls | 38 (37 – 44) | n/a |
| Builds | 12 (12 – 12) | n/a |
| Failed builds | 2 (1 – 2) | n/a |
| Read from build output (tokens, estimate) | 22,163 (17,493 – 23,358) | n/a |
| Read from tool help (tokens, estimate) | 0 (0 – 1,004) | n/a |
| Read from the web (tokens, estimate) | 767 (550 – 4,704) | n/a |

Cumulated after each step: does the learning cost of a tool pay off along the way?

| After step | JeKa | Gradle |
|---|---:|---:|
| 1-dates | $0.40, 224,374 tokens, 90 s | n/a |
| 2-okhttp | $1.00, 849,639 tokens, 371 s | n/a |
| 3-sleep-timer | $1.22, 1,150,949 tokens, 427 s | n/a |
| 4-queue-order | $1.87, 1,933,271 tokens, 529 s | n/a |
| 5-episode-links | $3.67, 3,818,544 tokens, 865 s | n/a |

Each step alone:

| Step | JeKa | Gradle |
|---|---:|---:|
| 1-dates | $0.40, 224,374 tokens, 90 s, 2 builds, 0 failed | n/a |
| 2-okhttp | $0.58, 625,265 tokens, 281 s, 6 builds, 1 failed | n/a |
| 3-sleep-timer | $0.26, 339,569 tokens, 70 s, 1 builds, 0 failed | n/a |
| 4-queue-order | $0.74, 782,322 tokens, 124 s, 1 builds, 0 failed | n/a |
| 5-episode-links | $1.79, 1,885,273 tokens, 336 s, 2 builds, 0 failed | n/a |

Failed runs:

- jeka run 1, step 3-sleep-timer: tests: 435 run, 2 failed

Runs to check by hand: a shell command names an outside URL, on a host that builds need:

- jeka run 1: `cd /work; cat app/jeka.properties app/dependencies.txt 2>/dev/null; jeka --llms 2>/dev/null | head -250; for m in "" -jvm; do curl -s https://repo1.maven.org/maven2/com/squareup/okhttp3/okhttp$m/5.4.0/okhttp$m-5.4.0.pom | sed -n '/<dependenc/,$p'; done`
- jeka run 2: `cd /work; jeka --llms 2>&1 | head -400; ls ~/.m2/repository/com/squareup/okhttp3 ~/.m2/repository/com/squareup/okhttp3/* 2>/dev/null; for a in okhttp okhttp-jvm okhttp-android okhttp-urlconnection mockwebserver; do echo "$a: $(curl -s -m 20 https://repo1.maven.org/maven2/com/squareup/okhttp3/$a/mave`
- jeka run 3: `cd /work; for f in app net/common net/ssl ui/glide ui/preferences net/download/service net/sync/service; do echo "== $f"; cat $f/jeka.project.deps; done; cat net/common/src/main/java/de/danoeh/antennapod/net/common/{AntennapodHttpClient,BasicAuthorizationInterceptor}.java; find . -path ./\*/jeka-out`
- jeka run 5: `cd /work; git grep -h "import okhttp3\|import okio\|import static okhttp3" | sort | uniq -c; find / -path /proc -prune -o \( -iname 'okhttp*' -o -iname 'okio*' -o -iname 'mockwebserver*' \) -print 2>/dev/null | grep -v jeka-output | head -40; curl -s https://repo1.maven.org/maven2/com/squareup/okhtt`
