# Campaign 2027-01-01-bookmarks

- Model: `claude-opus-5-6`, effort `medium`; Claude Code 2.1.355
- Tools: JeKa 0.12.5 (built from commit 13ee9959), Gradle 9.9.4; Java 21
- Runs from 2027-01-01T22:12:41+00:00 to 2027-01-01T22:25:09+00:00
- Limit per run: 90 min, 20,000,000 tokens

One run is one session: 1-create, then 2-search, then 3-links, then 4-reports. 
Median (min – max) over the **successful** runs. A run succeeds when, after every step, the agent's tests pass and the external acceptance test passes, within the limit. Read the success rate first: a tool with failed runs is measured on its easiest ones.

## Web closed

| | JeKa | Gradle |
|---|---:|---:|
| Successful runs | 5 / 5 | 0 / 0 |
| Stopped by the limit | 0 | 0 |
| Total tokens | 1,909,727 (1,463,200 – 2,063,382) | n/a |
| Input tokens, not cached | 62 (56 – 72) | n/a |
| Cache write tokens | 98,593 (79,788 – 100,860) | n/a |
| Cache read tokens | 1,758,724 (1,333,369 – 1,903,987) | n/a |
| Output tokens, thinking included | 54,705 (49,987 – 58,473) | n/a |
| Thinking tokens | 17,559 (14,778 – 17,861) | n/a |
| Time, end to end (s) | 1,481 (1,467 – 1,783) | n/a |
| of which build commands (s) | 761 (604 – 1,036) | n/a |
| of which downloading (s) | 118 (99 – 148) | n/a |
| Cost at API prices (USD) | 2.22 (1.90 – 2.36) | n/a |
| Turns | 36 (34 – 42) | n/a |
| Tool calls | 27 (26 – 31) | n/a |
| Builds | 12 (9 – 15) | n/a |
| Failed builds | 1 (0 – 2) | n/a |
| Read from build output (tokens, estimate) | 9,387 (6,575 – 12,258) | n/a |
| Read from tool help (tokens, estimate) | 0 (0 – 2,192) | n/a |
| Read from the web (tokens, estimate) | 0 (0 – 0) | n/a |

Cumulated after each step: does the learning cost of a tool pay off along the way?

| After step | JeKa | Gradle |
|---|---:|---:|
| 1-create | $0.64, 329,340 tokens, 384 s | n/a |
| 2-search | $1.08, 772,250 tokens, 656 s | n/a |
| 3-links | $1.43, 1,109,632 tokens, 899 s | n/a |
| 4-reports | $2.22, 1,909,727 tokens, 1,481 s | n/a |

Each step alone:

| Step | JeKa | Gradle |
|---|---:|---:|
| 1-create | $0.64, 329,340 tokens, 384 s, 3 builds, 0 failed | n/a |
| 2-search | $0.44, 369,265 tokens, 241 s, 3 builds, 0 failed | n/a |
| 3-links | $0.33, 359,310 tokens, 230 s, 2 builds, 0 failed | n/a |
| 4-reports | $0.66, 834,845 tokens, 595 s, 3 builds, 0 failed | n/a |

Runs to check by hand: a shell command names an outside URL, on a host that builds need:

- jeka run 1: `cd /work`
- jeka run 2: `cd /work`
- jeka run 3: `cd /work`
- jeka run 4: `cd /work`
- jeka run 5: `cd /work`
