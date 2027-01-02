# Campaign 2027-01-01-antennapod-doc

- Model: `claude-opus-5-6`, effort `medium`; Claude Code 2.1.355
- Tools: JeKa 0.12.5 (built from commit 13ee9959), Gradle 9.3.1; Java 21
- Runs from 2027-01-01T18:24:53+00:00 to 2027-01-01T19:18:52+00:00
- Limit per run: 180 min, 20,000,000 tokens

One run is one session: 1-dates, then 2-okhttp, then 3-sleep-timer, then 4-queue-order, then 5-episode-links. 
Median (min – max) over the **successful** runs. A run succeeds when, after every step, the agent's tests pass and the external acceptance test passes, within the limit. Read the success rate first: a tool with failed runs is measured on its easiest ones.

## Web closed

| | JeKa | Gradle |
|---|---:|---:|
| Successful runs | 4 / 5 | 0 / 0 |
| Stopped by the limit | 0 | 0 |
| Total tokens | 4,079,456 (3,613,128 – 4,436,767) | n/a |
| Input tokens, not cached | 74 (66 – 82) | n/a |
| Cache write tokens | 239,237 (234,970 – 244,097) | n/a |
| Cache read tokens | 3,788,660 (3,318,391 – 4,137,696) | n/a |
| Output tokens, thinking included | 54,479 (53,637 – 54,969) | n/a |
| Thinking tokens | 17,795 (16,363 – 18,194) | n/a |
| Time, end to end (s) | 847 (817 – 898) | n/a |
| of which build commands (s) | 415 (339 – 446) | n/a |
| of which downloading (s) | 70 (54 – 107) | n/a |
| Cost at API prices (USD) | 3.74 (3.66 – 3.88) | n/a |
| Turns | 46 (42 – 54) | n/a |
| Tool calls | 41 (37 – 49) | n/a |
| Builds | 12 (12 – 15) | n/a |
| Failed builds | 2 (1 – 3) | n/a |
| Read from build output (tokens, estimate) | 21,708 (17,493 – 23,358) | n/a |
| Read from tool help (tokens, estimate) | 0 (0 – 1,004) | n/a |
| Read from the web (tokens, estimate) | 1,520 (550 – 4,704) | n/a |

Cumulated after each step: does the learning cost of a tool pay off along the way?

| After step | JeKa | Gradle |
|---|---:|---:|
| 1-dates | $0.38, 197,252 tokens, 88 s | n/a |
| 2-okhttp | $1.03, 880,916 tokens, 323 s | n/a |
| 3-sleep-timer | $1.27, 1,254,755 tokens, 385 s | n/a |
| 4-queue-order | $1.99, 2,158,942 tokens, 521 s | n/a |
| 5-episode-links | $3.74, 4,079,456 tokens, 847 s | n/a |

Each step alone:

| Step | JeKa | Gradle |
|---|---:|---:|
| 1-dates | $0.38, 197,252 tokens, 88 s, 2 builds, 0 failed | n/a |
| 2-okhttp | $0.62, 685,684 tokens, 235 s, 6 builds, 1 failed | n/a |
| 3-sleep-timer | $0.26, 376,376 tokens, 68 s, 1 builds, 0 failed | n/a |
| 4-queue-order | $0.73, 904,187 tokens, 133 s, 1 builds, 0 failed | n/a |
| 5-episode-links | $1.78, 1,916,671 tokens, 326 s, 2 builds, 0 failed | n/a |

Failed runs:

- jeka run 1, step 3-sleep-timer: tests: 435 run, 2 failed

Runs to check by hand: a shell command names an outside URL, on a host that builds need:

- jeka run 1: `cd /work; cat app/jeka.properties app/dependencies.txt 2>/dev/null; jeka --llms 2>/dev/null | head -250; for m in "" -jvm; do curl -s https://repo1.maven.org/maven2/com/squareup/okhttp3/okhttp$m/5.4.0/okhttp$m-5.4.0.pom | sed -n '/<dependenc/,$p'; done`
- jeka run 2: `cd /work; jeka --llms 2>&1 | head -400; ls ~/.m2/repository/com/squareup/okhttp3 ~/.m2/repository/com/squareup/okhttp3/* 2>/dev/null; for a in okhttp okhttp-jvm okhttp-android okhttp-urlconnection mockwebserver; do echo "$a: $(curl -s -m 20 https://repo1.maven.org/maven2/com/squareup/okhttp3/$a/mave`
- jeka run 3: `cd /work; for f in app net/common net/ssl ui/glide ui/preferences net/download/service net/sync/service; do echo "== $f"; cat $f/jeka.project.deps; done; cat net/common/src/main/java/de/danoeh/antennapod/net/common/{AntennapodHttpClient,BasicAuthorizationInterceptor}.java; find . -path ./\*/jeka-out`
- jeka run 4: `cd /work; for m in "okhttp okhttp-jvm okhttp-android okhttp-bom okhttp-urlconnection okhttp-java-net-cookiejar logging-interceptor okhttp-tls mockwebserver"; do for a in $m; do echo "$a $(curl -s -o /dev/null -w '%{http_code}' https://repo1.maven.org/maven2/com/squareup/okhttp3/$a/5.4.0/$a-5.4.0.pom`
- jeka run 5: `cd /work; git grep -h "import okhttp3\|import okio\|import static okhttp3" | sort | uniq -c; find / -path /proc -prune -o \( -iname 'okhttp*' -o -iname 'okio*' -o -iname 'mockwebserver*' \) -print 2>/dev/null | grep -v jeka-output | head -40; curl -s https://repo1.maven.org/maven2/com/squareup/okhtt`
