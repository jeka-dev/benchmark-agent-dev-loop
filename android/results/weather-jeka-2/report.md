# Campaign weather-jeka-2

- Model: `claude-opus-5-6`, effort `medium`; Claude Code 2.1.355
- Tools: JeKa 0.12.5 (built from commit 4dcd54a2), Gradle 9.9.4; Java 21
- Runs from 2026-12-29T16:06:57+00:00 to 2026-12-29T16:08:51+00:00
- Limit per run: 90 min, 20,000,000 tokens

One run is one session: 1-create, then 2-editions, then 3-release, then 4-offline. 
Median (min – max) over the **successful** runs. A run succeeds when, after every step, the agent's tests pass and the external acceptance test passes, within the limit. Read the success rate first: a tool with failed runs is measured on its easiest ones.

## Web closed

| | JeKa | Gradle |
|---|---:|---:|
| Successful runs | 2 / 3 | 0 / 0 |
| Stopped by the limit | 0 | 0 |
| Total tokens | 1,102,184 (1,090,227 – 1,114,142) | n/a |
| Input tokens, not cached | 51 (48 – 54) | n/a |
| Cache write tokens | 57,284 (56,321 – 58,246) | n/a |
| Cache read tokens | 1,012,622 (1,000,883 – 1,024,360) | n/a |
| Output tokens, thinking included | 32,228 (31,482 – 32,975) | n/a |
| Thinking tokens | 4,814 (4,537 – 5,091) | n/a |
| Time, end to end (s) | 975 (959 – 992) | n/a |
| of which build commands (s) | 520 (505 – 536) | n/a |
| of which downloading (s) | 82 (71 – 93) | n/a |
| Cost at API prices (USD) | 1.31 (1.30 – 1.31) | n/a |
| Turns | 27 (23 – 31) | n/a |
| Tool calls | 21 (18 – 24) | n/a |
| Builds | 8 (8 – 9) | n/a |
| Failed builds | 0 (0 – 0) | n/a |
| Read from build output (tokens, estimate) | 5,732 (5,268 – 6,196) | n/a |
| Read from tool help (tokens, estimate) | 2,419 (507 – 4,331) | n/a |
| Read from the web (tokens, estimate) | 0 (0 – 0) | n/a |

Cumulated after each step: does the learning cost of a tool pay off along the way?

| After step | JeKa | Gradle |
|---|---:|---:|
| 1-create | $0.54, 281,641 tokens, 268 s | n/a |
| 2-editions | $0.77, 493,842 tokens, 380 s | n/a |
| 3-release | $0.95, 737,894 tokens, 604 s | n/a |
| 4-offline | $1.31, 1,102,184 tokens, 975 s | n/a |

Each step alone:

| Step | JeKa | Gradle |
|---|---:|---:|
| 1-create | $0.54, 281,641 tokens, 268 s, 2 builds, 0 failed | n/a |
| 2-editions | $0.23, 212,200 tokens, 112 s, 2 builds, 0 failed | n/a |
| 3-release | $0.19, 244,052 tokens, 224 s, 2 builds, 0 failed | n/a |
| 4-offline | $0.35, 364,290 tokens, 371 s, 2 builds, 0 failed | n/a |

Failed runs:

- jeka run 3, step 4-offline: free: opened without connection, it shows the last cities, free: a city without temperature is shown, paid: opened without connection, it shows the last cities, paid: a city without temperature is shown

Runs to check by hand: a shell command names an outside URL, on a host that builds need:

- jeka run 1: `cd /tmp; ls -la /dev/kvm; nproc; free -g|head -2; jeka -cp=dev.jeka:android-plugin:0.12.5-0 android: --doc | head -150; jeka -cp=dev.jeka:kotlin-plugin kotlin: --doc | head -80`
- jeka run 2: `cd /work`
- jeka run 3: `cd /work; ls -la . /dev/kvm; nproc; free -g|head -2; jeka -cp=dev.jeka:android-plugin:0.12.5-0 android: --doc | head -150; jeka -cp=dev.jeka:kotlin-plugin kotlin: --doc | head -60; for a in com/squareup/okhttp3/okhttp org/jetbrains/kotlinx/kotlinx-serialization-json org/jetbrains/kotlinx/kotlinx-cor`
