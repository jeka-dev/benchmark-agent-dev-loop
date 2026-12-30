# Campaign all-weather-opus-5.6-medium

- Model: `claude-opus-5-6`, effort `medium`; Claude Code 2.1.355
- Tools: JeKa 0.12.5 (built from commit c3d9e367), Gradle 9.9.4; Java 21
- Runs from 2026-12-30T23:19:15+00:00 to 2026-12-30T23:24:04+00:00
- Limit per run: 90 min, 20,000,000 tokens

One run is one session: 1-create, then 2-editions, then 3-release, then 4-offline. 
Median (min – max) over the **successful** runs. A run succeeds when, after every step, the agent's tests pass and the external acceptance test passes, within the limit. Read the success rate first: a tool with failed runs is measured on its easiest ones.

## Web closed

| | JeKa | Gradle |
|---|---:|---:|
| Successful runs | 3 / 5 | 0 / 0 |
| Stopped by the limit | 0 | 0 |
| Total tokens | 1,336,753 (1,294,555 – 1,530,080) | n/a |
| Input tokens, not cached | 56 (54 – 56) | n/a |
| Cache write tokens | 71,967 (62,049 – 73,752) | n/a |
| Cache read tokens | 1,239,363 (1,185,393 – 1,419,994) | n/a |
| Output tokens, thinking included | 35,356 (35,285 – 38,063) | n/a |
| Thinking tokens | 6,438 (6,339 – 6,613) | n/a |
| Time, end to end (s) | 931 (893 – 1,070) | n/a |
| of which build commands (s) | 419 (402 – 480) | n/a |
| of which downloading (s) | 76 (58 – 121) | n/a |
| Cost at API prices (USD) | 1.53 (1.45 – 1.62) | n/a |
| Turns | 29 (28 – 30) | n/a |
| Tool calls | 23 (21 – 24) | n/a |
| Builds | 10 (7 – 12) | n/a |
| Failed builds | 1 (1 – 1) | n/a |
| Read from build output (tokens, estimate) | 7,110 (5,256 – 7,537) | n/a |
| Read from tool help (tokens, estimate) | 1,038 (536 – 3,656) | n/a |
| Read from the web (tokens, estimate) | 0 (0 – 7,478) | n/a |

Cumulated after each step: does the learning cost of a tool pay off along the way?

| After step | JeKa | Gradle |
|---|---:|---:|
| 1-create | $0.70, 377,849 tokens, 280 s | n/a |
| 2-editions | $0.92, 592,281 tokens, 384 s | n/a |
| 3-release | $1.19, 941,574 tokens, 668 s | n/a |
| 4-offline | $1.53, 1,336,753 tokens, 931 s | n/a |

Each step alone:

| Step | JeKa | Gradle |
|---|---:|---:|
| 1-create | $0.70, 377,849 tokens, 280 s, 4 builds, 1 failed | n/a |
| 2-editions | $0.22, 216,034 tokens, 115 s, 2 builds, 0 failed | n/a |
| 3-release | $0.21, 312,080 tokens, 193 s, 2 builds, 0 failed | n/a |
| 4-offline | $0.35, 361,677 tokens, 272 s, 2 builds, 0 failed | n/a |

Failed runs:

- jeka run 4, step 3-release: tests: 0 run, 0 failed
- jeka run 5, step 2-editions: tests: 0 run, 0 failed

Runs to check by hand: a shell command names an outside URL, on a host that builds need:

- jeka run 1: `cd /work; jeka -cp=dev.jeka:android-plugin:0.12.5-0 android: --doc; jeka -cp=dev.jeka:kotlin-plugin kotlin: --doc; ls /dev/kvm; nproc; free -g|head -2`
- jeka run 2: `cd /work; P="-cp=dev.jeka:android-plugin:0.12.5-0"; jeka $P android: --doc 2>&1 | head -150; jeka -cp=dev.jeka:kotlin-plugin kotlin: --doc 2>&1 | head -60`
- jeka run 3: `cd /work; ls -la /dev/kvm; nproc; free -g|head -2; ls ~/.jeka/cache ~/.jeka/cache/android 2>&1; jeka -cp=dev.jeka:android-plugin:0.12.5-0 android: --doc`
- jeka run 4: `mkdir -p /work && cd /work`
- jeka run 5: `cd /tmp; ls -l /dev/kvm; nproc; free -g|head -2; which python3 node; find ~/.jeka /opt/jeka -maxdepth 3 | head -40`
