# Campaign all-expenses-opus-5.6-medium

- Model: `claude-opus-5-6`, effort `medium`; Claude Code 2.1.355
- Tools: JeKa 0.12.5 (built from commit 6fb52eeb), Gradle 9.9.4; Java 21
- Runs from 2026-12-31T00:56:09+00:00 to 2026-12-31T01:17:55+00:00
- Limit per run: 90 min, 20,000,000 tokens

One run is one session: 1-create, then 2-split, then 3-french, then 4-budget. 
Median (min – max) over the **successful** runs. A run succeeds when, after every step, the agent's tests pass and the external acceptance test passes, within the limit. Read the success rate first: a tool with failed runs is measured on its easiest ones.

## Web closed

| | JeKa | Gradle |
|---|---:|---:|
| Successful runs | 5 / 5 | 0 / 0 |
| Stopped by the limit | 0 | 0 |
| Total tokens | 1,525,508 (1,144,963 – 2,858,999) | n/a |
| Input tokens, not cached | 60 (50 – 86) | n/a |
| Cache write tokens | 84,026 (72,933 – 120,273) | n/a |
| Cache read tokens | 1,381,782 (1,025,244 – 2,682,206) | n/a |
| Output tokens, thinking included | 49,230 (46,736 – 56,434) | n/a |
| Thinking tokens | 9,589 (7,577 – 10,812) | n/a |
| Time, end to end (s) | 1,188 (1,055 – 2,353) | n/a |
| of which build commands (s) | 471 (432 – 1,554) | n/a |
| of which downloading (s) | 87 (84 – 131) | n/a |
| Cost at API prices (USD) | 1.97 (1.72 – 2.63) | n/a |
| Turns | 34 (28 – 47) | n/a |
| Tool calls | 25 (21 – 36) | n/a |
| Builds | 8 (7 – 16) | n/a |
| Failed builds | 0 (0 – 3) | n/a |
| Read from build output (tokens, estimate) | 8,375 (6,533 – 13,578) | n/a |
| Read from tool help (tokens, estimate) | 0 (0 – 1,948) | n/a |
| Read from the web (tokens, estimate) | 0 (0 – 184) | n/a |

Cumulated after each step: does the learning cost of a tool pay off along the way?

| After step | JeKa | Gradle |
|---|---:|---:|
| 1-create | $0.69, 378,460 tokens, 399 s | n/a |
| 2-split | $1.03, 639,305 tokens, 675 s | n/a |
| 3-french | $1.42, 944,280 tokens, 882 s | n/a |
| 4-budget | $1.97, 1,525,508 tokens, 1,188 s | n/a |

Each step alone:

| Step | JeKa | Gradle |
|---|---:|---:|
| 1-create | $0.69, 378,460 tokens, 399 s, 5 builds, 0 failed | n/a |
| 2-split | $0.34, 279,829 tokens, 179 s, 1 builds, 0 failed | n/a |
| 3-french | $0.40, 315,810 tokens, 200 s, 1 builds, 0 failed | n/a |
| 4-budget | $0.47, 607,859 tokens, 314 s, 1 builds, 0 failed | n/a |

Runs to check by hand: a shell command names an outside URL, on a host that builds need:

- jeka run 1: `cd /work; ls -l /dev/kvm; nproc; free -g | head -2`
- jeka run 2: `cd /work`
- jeka run 3: `P=com/example/expenses`
- jeka run 4: `cd /work`
- jeka run 5: `cd /work`
