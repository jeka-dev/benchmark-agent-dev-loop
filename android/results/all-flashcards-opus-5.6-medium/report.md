# Campaign all-flashcards-opus-5.6-medium

- Model: `claude-opus-5-6`, effort `medium`; Claude Code 2.1.355
- Tools: JeKa 0.12.5 (built from commit 6fb52eeb), Gradle 9.9.4; Java 21
- Runs from 2026-12-31T02:58:26+00:00 to 2026-12-31T03:17:20+00:00
- Limit per run: 90 min, 20,000,000 tokens

One run is one session: 1-create, then 2-review, then 3-import, then 4-reports. 
Median (min – max) over the **successful** runs. A run succeeds when, after every step, the agent's tests pass and the external acceptance test passes, within the limit. Read the success rate first: a tool with failed runs is measured on its easiest ones.

## Web closed

| | JeKa | Gradle |
|---|---:|---:|
| Successful runs | 5 / 5 | 0 / 0 |
| Stopped by the limit | 0 | 0 |
| Total tokens | 1,260,343 (1,054,340 – 1,700,234) | n/a |
| Input tokens, not cached | 54 (48 – 62) | n/a |
| Cache write tokens | 73,393 (64,526 – 95,958) | n/a |
| Cache read tokens | 1,145,116 (949,217 – 1,565,214) | n/a |
| Output tokens, thinking included | 43,096 (40,549 – 49,533) | n/a |
| Thinking tokens | 12,385 (10,348 – 13,929) | n/a |
| Time, end to end (s) | 1,419 (1,087 – 2,200) | n/a |
| of which build commands (s) | 936 (577 – 1,469) | n/a |
| of which downloading (s) | 117 (104 – 143) | n/a |
| Cost at API prices (USD) | 1.65 (1.52 – 2.03) | n/a |
| Turns | 28 (24 – 36) | n/a |
| Tool calls | 21 (17 – 28) | n/a |
| Builds | 11 (9 – 16) | n/a |
| Failed builds | 2 (0 – 4) | n/a |
| Read from build output (tokens, estimate) | 11,256 (7,895 – 14,913) | n/a |
| Read from tool help (tokens, estimate) | 0 (0 – 0) | n/a |
| Read from the web (tokens, estimate) | 0 (0 – 0) | n/a |

Cumulated after each step: does the learning cost of a tool pay off along the way?

| After step | JeKa | Gradle |
|---|---:|---:|
| 1-create | $0.48, 217,689 tokens, 331 s | n/a |
| 2-review | $0.88, 516,130 tokens, 641 s | n/a |
| 3-import | $1.26, 821,021 tokens, 966 s | n/a |
| 4-reports | $1.65, 1,260,343 tokens, 1,419 s | n/a |

Each step alone:

| Step | JeKa | Gradle |
|---|---:|---:|
| 1-create | $0.48, 217,689 tokens, 331 s, 4 builds, 0 failed | n/a |
| 2-review | $0.42, 284,186 tokens, 266 s, 2 builds, 1 failed | n/a |
| 3-import | $0.38, 290,148 tokens, 233 s, 2 builds, 0 failed | n/a |
| 4-reports | $0.37, 439,322 tokens, 492 s, 3 builds, 1 failed | n/a |

Runs to check by hand: a shell command names an outside URL, on a host that builds need:

- jeka run 1: `cd /work`
- jeka run 2: `cd /work`
- jeka run 3: `cd /work`
- jeka run 4: `cd /work`
- jeka run 5: `cd /work; (jeka android: --doc > /tmp/doc.txt 2>&1)`
