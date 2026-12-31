# Campaign all-weather-opus-5.6-medium-2

- Model: `claude-opus-5-6`, effort `medium`; Claude Code 2.1.355
- Tools: JeKa 0.12.5 (built from commit 6fb52eeb), Gradle 9.9.4; Java 21
- Runs from 2026-12-31T00:12:26+00:00 to 2026-12-31T00:18:55+00:00
- Limit per run: 90 min, 20,000,000 tokens

One run is one session: 1-create, then 2-editions, then 3-release, then 4-offline. 
Median (min – max) over the **successful** runs. A run succeeds when, after every step, the agent's tests pass and the external acceptance test passes, within the limit. Read the success rate first: a tool with failed runs is measured on its easiest ones.

## Web closed

| | JeKa | Gradle |
|---|---:|---:|
| Successful runs | 5 / 5 | 0 / 0 |
| Stopped by the limit | 0 | 0 |
| Total tokens | 1,327,132 (1,103,750 – 1,586,813) | n/a |
| Input tokens, not cached | 54 (44 – 62) | n/a |
| Cache write tokens | 65,402 (63,111 – 74,304) | n/a |
| Cache read tokens | 1,225,823 (1,005,978 – 1,476,280) | n/a |
| Output tokens, thinking included | 36,167 (34,617 – 36,697) | n/a |
| Thinking tokens | 6,803 (5,918 – 7,269) | n/a |
| Time, end to end (s) | 881 (834 – 1,153) | n/a |
| of which build commands (s) | 538 (381 – 828) | n/a |
| of which downloading (s) | 85 (68 – 144) | n/a |
| Cost at API prices (USD) | 1.50 (1.40 – 1.61) | n/a |
| Turns | 28 (22 – 38) | n/a |
| Tool calls | 22 (17 – 31) | n/a |
| Builds | 9 (9 – 15) | n/a |
| Failed builds | 1 (0 – 3) | n/a |
| Read from build output (tokens, estimate) | 6,829 (5,861 – 10,465) | n/a |
| Read from tool help (tokens, estimate) | 550 (535 – 7,912) | n/a |
| Read from the web (tokens, estimate) | 284 (0 – 1,668) | n/a |

Cumulated after each step: does the learning cost of a tool pay off along the way?

| After step | JeKa | Gradle |
|---|---:|---:|
| 1-create | $0.69, 408,178 tokens, 297 s | n/a |
| 2-editions | $0.96, 640,741 tokens, 418 s | n/a |
| 3-release | $1.16, 992,436 tokens, 611 s | n/a |
| 4-offline | $1.50, 1,327,132 tokens, 881 s | n/a |

Each step alone:

| Step | JeKa | Gradle |
|---|---:|---:|
| 1-create | $0.69, 408,178 tokens, 297 s, 4 builds, 1 failed | n/a |
| 2-editions | $0.24, 197,966 tokens, 132 s, 2 builds, 0 failed | n/a |
| 3-release | $0.20, 290,373 tokens, 202 s, 2 builds, 0 failed | n/a |
| 4-offline | $0.34, 334,696 tokens, 298 s, 2 builds, 0 failed | n/a |

Runs to check by hand: a shell command names an outside URL, on a host that builds need:

- jeka run 1: `cd /work; jeka -cp=dev.jeka:android-plugin:0.12.5-0 android: --doc 2>&1 | head -150; jeka -cp=dev.jeka:kotlin-plugin kotlin: --doc 2>&1 | head -60`
- jeka run 2: `cd /work; ls -la /dev/kvm; nproc; free -g | head -2; df -h /work | tail -1; ls -a ~/.jeka ~/.jeka/cache; ls -a; jeka -cp=dev.jeka:android-plugin:0.12.5-0 android: --doc | cut -c1-260; jeka -cp=dev.jeka:kotlin-plugin kotlin: --doc | cut -c1-260`
- jeka run 3: `cd /work; ls -l /dev/kvm; nproc; free -g | head -2; df -h /work | tail -1; ls ~/.jeka ~/.jeka/cache`
- jeka run 4: `cd /work; jeka -cp=dev.jeka:android-plugin:0.12.5-0 android: --doc | cut -c1-260; ls -l /dev/kvm; nproc; free -g|head -2; which python3`
- jeka run 5: `cd /work; ls -la /dev/kvm; nproc; free -g|head -2; df -h /work|tail -1; id; (jeka -cp=dev.jeka:kotlin-plugin kotlin: --doc; jeka -cp=dev.jeka:android-plugin:0.12.5-0 android: --doc) 2>&1 | cut -c1-220`
