# Campaign 2027-01-01-flashcards

- Model: `claude-opus-5-6`, effort `medium`; Claude Code 2.1.355
- Tools: JeKa 0.12.5 (built from commit 13ee9959), Gradle 9.9.4; Java 21
- Runs from 2027-01-01T23:14:21+00:00 to 2027-01-01T23:46:47+00:00
- Limit per run: 90 min, 20,000,000 tokens

One run is one session: 1-create, then 2-review, then 3-import, then 4-reports. 
Median (min – max) over the **successful** runs. A run succeeds when, after every step, the agent's tests pass and the external acceptance test passes, within the limit. Read the success rate first: a tool with failed runs is measured on its easiest ones.

## Web closed

| | JeKa | Gradle |
|---|---:|---:|
| Successful runs | 5 / 5 | 0 / 0 |
| Stopped by the limit | 0 | 0 |
| Total tokens | 1,540,332 (1,127,130 – 2,021,523) | n/a |
| Input tokens, not cached | 58 (50 – 68) | n/a |
| Cache write tokens | 85,517 (67,175 – 100,157) | n/a |
| Cache read tokens | 1,400,527 (1,020,373 – 1,869,683) | n/a |
| Output tokens, thinking included | 44,230 (39,532 – 51,615) | n/a |
| Thinking tokens | 12,301 (8,979 – 16,919) | n/a |
| Time, end to end (s) | 1,285 (1,046 – 2,451) | n/a |
| of which build commands (s) | 815 (554 – 1,763) | n/a |
| of which downloading (s) | 102 (70 – 164) | n/a |
| Cost at API prices (USD) | 1.93 (1.53 – 2.21) | n/a |
| Turns | 32 (26 – 36) | n/a |
| Tool calls | 24 (19 – 28) | n/a |
| Builds | 10 (9 – 15) | n/a |
| Failed builds | 1 (0 – 2) | n/a |
| Read from build output (tokens, estimate) | 9,668 (8,656 – 14,833) | n/a |
| Read from tool help (tokens, estimate) | 0 (0 – 0) | n/a |
| Read from the web (tokens, estimate) | 0 (0 – 0) | n/a |

Cumulated after each step: does the learning cost of a tool pay off along the way?

| After step | JeKa | Gradle |
|---|---:|---:|
| 1-create | $0.47, 212,822 tokens, 291 s | n/a |
| 2-review | $0.85, 490,564 tokens, 518 s | n/a |
| 3-import | $1.24, 783,207 tokens, 720 s | n/a |
| 4-reports | $1.93, 1,540,332 tokens, 1,285 s | n/a |

Each step alone:

| Step | JeKa | Gradle |
|---|---:|---:|
| 1-create | $0.47, 212,822 tokens, 291 s, 3 builds, 0 failed | n/a |
| 2-review | $0.39, 279,283 tokens, 227 s, 2 builds, 0 failed | n/a |
| 3-import | $0.37, 292,643 tokens, 207 s, 2 builds, 0 failed | n/a |
| 4-reports | $0.64, 874,401 tokens, 577 s, 3 builds, 0 failed | n/a |

Runs to check by hand: a shell command names an outside URL, on a host that builds need:

- jeka run 1: `cd /work`
- jeka run 2: `cd /work`
- jeka run 3: `cd /work`
- jeka run 4: `cd /work; P=src/main/kotlin/com/example/flashcards`
- jeka run 5: `cd /work`
