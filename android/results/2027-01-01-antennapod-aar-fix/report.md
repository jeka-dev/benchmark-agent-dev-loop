# Campaign 2027-01-01-antennapod-aar-fix

- Model: `claude-opus-5-6`, effort `medium`; Claude Code 2.1.355
- Tools: JeKa 0.12.5 (built from commit 15dca93b), Gradle 9.3.1; Java 21
- Runs from 2027-01-01T14:37:17+00:00 to 2027-01-01T14:39:37+00:00
- Limit per run: 180 min, 20,000,000 tokens

One run is one session: 1-dates, then 2-okhttp, then 3-sleep-timer, then 4-queue-order, then 5-episode-links. 
Median (min – max) over the **successful** runs. A run succeeds when, after every step, the agent's tests pass and the external acceptance test passes, within the limit. Read the success rate first: a tool with failed runs is measured on its easiest ones.

## Web closed

| | JeKa | Gradle |
|---|---:|---:|
| Successful runs | 3 / 3 | 0 / 0 |
| Stopped by the limit | 0 | 0 |
| Total tokens | 5,268,427 (4,254,598 – 5,643,846) | n/a |
| Input tokens, not cached | 86 (80 – 90) | n/a |
| Cache write tokens | 260,706 (236,231 – 262,125) | n/a |
| Cache read tokens | 4,950,803 (3,962,667 – 5,324,095) | n/a |
| Output tokens, thinking included | 56,832 (55,620 – 57,536) | n/a |
| Thinking tokens | 15,863 (13,749 – 17,659) | n/a |
| Time, end to end (s) | 970 (831 – 978) | n/a |
| of which build commands (s) | 538 (375 – 693) | n/a |
| of which downloading (s) | 59 (52 – 61) | n/a |
| Cost at API prices (USD) | 4.21 (3.80 – 4.31) | n/a |
| Turns | 55 (52 – 61) | n/a |
| Tool calls | 50 (47 – 56) | n/a |
| Builds | 20 (19 – 22) | n/a |
| Failed builds | 3 (2 – 5) | n/a |
| Read from build output (tokens, estimate) | 26,371 (20,849 – 26,944) | n/a |
| Read from tool help (tokens, estimate) | 536 (0 – 4,809) | n/a |
| Read from the web (tokens, estimate) | 4,088 (2,721 – 4,562) | n/a |

Cumulated after each step: does the learning cost of a tool pay off along the way?

| After step | JeKa | Gradle |
|---|---:|---:|
| 1-dates | $0.44, 209,107 tokens, 101 s | n/a |
| 2-okhttp | $1.28, 1,161,462 tokens, 364 s | n/a |
| 3-sleep-timer | $1.65, 1,604,529 tokens, 446 s | n/a |
| 4-queue-order | $2.34, 2,551,351 tokens, 566 s | n/a |
| 5-episode-links | $4.21, 5,268,427 tokens, 970 s | n/a |

Each step alone:

| Step | JeKa | Gradle |
|---|---:|---:|
| 1-dates | $0.44, 209,107 tokens, 101 s, 3 builds, 0 failed | n/a |
| 2-okhttp | $0.82, 956,779 tokens, 260 s, 11 builds, 1 failed | n/a |
| 3-sleep-timer | $0.30, 540,069 tokens, 74 s, 2 builds, 1 failed | n/a |
| 4-queue-order | $0.71, 962,834 tokens, 136 s, 2 builds, 1 failed | n/a |
| 5-episode-links | $1.82, 2,413,440 tokens, 317 s, 2 builds, 0 failed | n/a |

Runs to check by hand: a shell command names an outside URL, on a host that builds need:

- jeka run 2: `cd /tmp; for a in okhttp okhttp-android okhttp-jvm okhttp-urlconnection okhttp-java-net-cookiejar okhttp-bom; do echo "== $a"; curl -s https://repo1.maven.org/maven2/com/squareup/okhttp3/$a/5.4.0/$a-5.4.0.pom | grep -vE "license|developer|scm" | sed -n '/<packaging>\|<depend/,$p'; done; curl -s http`
- jeka run 3: `cd /work; cat net/ssl/src/main/java/de/danoeh/antennapod/net/ssl/SslClientSetup.java ui/glide/src/main/java/de/danoeh/antennapod/ui/glide/*OkHttp*.java net/common/src/main/java/de/danoeh/antennapod/net/common/AntennapodHttpClient.java; cd /tmp; curl -sS https://repo1.maven.org/maven2/com/squareup/ok`
- jeka run 4: `cd /work; jeka android: --doc; jeka project: --doc | head -120; ls ~/.jeka ~/.jeka/cache; ls ~/.jeka/cache/* -d; find / -iname '*okhttp*' -not -path '/proc/*' 2>/dev/null | head -40; git check-ignore -v jeka-output; curl -sI https://repo1.maven.org/maven2/com/squareup/okhttp3/okhttp/5.4.0/okhttp-5.4`
