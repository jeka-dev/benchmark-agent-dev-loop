# Campaign all-bookmarks-opus-5.6-medium

- Model: `claude-opus-5-6`, effort `medium`; Claude Code 2.1.355
- Tools: JeKa 0.12.5 (built from commit 6fb52eeb), Gradle 9.9.4; Java 21
- Runs from 2026-12-31T02:01:19+00:00 to 2026-12-31T02:10:57+00:00
- Limit per run: 90 min, 20,000,000 tokens

One run is one session: 1-create, then 2-search, then 3-links, then 4-reports. 
Median (min – max) over the **successful** runs. A run succeeds when, after every step, the agent's tests pass and the external acceptance test passes, within the limit. Read the success rate first: a tool with failed runs is measured on its easiest ones.

## Web closed

| | JeKa | Gradle |
|---|---:|---:|
| Successful runs | 5 / 5 | 0 / 0 |
| Stopped by the limit | 0 | 0 |
| Total tokens | 1,630,647 (1,318,625 – 1,840,615) | n/a |
| Input tokens, not cached | 56 (54 – 62) | n/a |
| Cache write tokens | 83,620 (79,086 – 99,567) | n/a |
| Cache read tokens | 1,499,887 (1,188,405 – 1,693,800) | n/a |
| Output tokens, thinking included | 49,580 (47,432 – 58,225) | n/a |
| Thinking tokens | 14,070 (13,413 – 17,399) | n/a |
| Time, end to end (s) | 1,470 (1,163 – 1,684) | n/a |
| of which build commands (s) | 870 (511 – 1,214) | n/a |
| of which downloading (s) | 110 (92 – 124) | n/a |
| Cost at API prices (USD) | 1.93 (1.88 – 2.27) | n/a |
| Turns | 38 (28 – 39) | n/a |
| Tool calls | 28 (20 – 30) | n/a |
| Builds | 11 (7 – 17) | n/a |
| Failed builds | 0 (0 – 1) | n/a |
| Read from build output (tokens, estimate) | 8,601 (4,384 – 14,011) | n/a |
| Read from tool help (tokens, estimate) | 181 (0 – 1,430) | n/a |
| Read from the web (tokens, estimate) | 0 (0 – 0) | n/a |

Cumulated after each step: does the learning cost of a tool pay off along the way?

| After step | JeKa | Gradle |
|---|---:|---:|
| 1-create | $0.60, 284,687 tokens, 380 s | n/a |
| 2-search | $1.00, 603,152 tokens, 668 s | n/a |
| 3-links | $1.31, 861,735 tokens, 879 s | n/a |
| 4-reports | $1.93, 1,630,647 tokens, 1,470 s | n/a |

Each step alone:

| Step | JeKa | Gradle |
|---|---:|---:|
| 1-create | $0.60, 284,687 tokens, 380 s, 4 builds, 0 failed | n/a |
| 2-search | $0.39, 304,800 tokens, 238 s, 3 builds, 0 failed | n/a |
| 3-links | $0.29, 237,627 tokens, 191 s, 1 builds, 0 failed | n/a |
| 4-reports | $0.63, 739,298 tokens, 604 s, 4 builds, 0 failed | n/a |

Runs to check by hand: a shell command names an outside URL, on a host that builds need:

- jeka run 1: `cd /work`
- jeka run 2: `cd /work`
- jeka run 3: `cd /work`
- jeka run 4: `cd /work`
- jeka run 5: `cd /work`
