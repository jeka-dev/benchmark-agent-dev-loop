# Campaign 2027-01-01-expenses

- Model: `claude-opus-5-6`, effort `medium`; Claude Code 2.1.355
- Tools: JeKa 0.12.5 (built from commit 13ee9959), Gradle 9.9.4; Java 21
- Runs from 2027-01-01T21:09:29+00:00 to 2027-01-01T21:22:00+00:00
- Limit per run: 90 min, 20,000,000 tokens

One run is one session: 1-create, then 2-split, then 3-french, then 4-budget. 
Median (min – max) over the **successful** runs. A run succeeds when, after every step, the agent's tests pass and the external acceptance test passes, within the limit. Read the success rate first: a tool with failed runs is measured on its easiest ones.

## Web closed

| | JeKa | Gradle |
|---|---:|---:|
| Successful runs | 5 / 5 | 0 / 0 |
| Stopped by the limit | 0 | 0 |
| Total tokens | 1,540,544 (1,181,945 – 2,290,907) | n/a |
| Input tokens, not cached | 66 (50 – 80) | n/a |
| Cache write tokens | 76,346 (67,993 – 111,614) | n/a |
| Cache read tokens | 1,418,938 (1,065,340 – 2,124,320) | n/a |
| Output tokens, thinking included | 45,194 (42,487 – 57,740) | n/a |
| Thinking tokens | 9,291 (8,518 – 12,978) | n/a |
| Time, end to end (s) | 1,368 (1,133 – 1,858) | n/a |
| of which build commands (s) | 676 (384 – 1,105) | n/a |
| of which downloading (s) | 102 (90 – 248) | n/a |
| Cost at API prices (USD) | 1.80 (1.62 – 2.45) | n/a |
| Turns | 37 (25 – 44) | n/a |
| Tool calls | 27 (19 – 33) | n/a |
| Builds | 10 (7 – 14) | n/a |
| Failed builds | 0 (0 – 3) | n/a |
| Read from build output (tokens, estimate) | 8,896 (5,369 – 17,109) | n/a |
| Read from tool help (tokens, estimate) | 0 (0 – 0) | n/a |
| Read from the web (tokens, estimate) | 0 (0 – 0) | n/a |

Cumulated after each step: does the learning cost of a tool pay off along the way?

| After step | JeKa | Gradle |
|---|---:|---:|
| 1-create | $0.68, 393,462 tokens, 515 s | n/a |
| 2-split | $0.99, 674,940 tokens, 746 s | n/a |
| 3-french | $1.34, 927,577 tokens, 941 s | n/a |
| 4-budget | $1.80, 1,540,544 tokens, 1,368 s | n/a |

Each step alone:

| Step | JeKa | Gradle |
|---|---:|---:|
| 1-create | $0.68, 393,462 tokens, 515 s, 4 builds, 0 failed | n/a |
| 2-split | $0.38, 291,806 tokens, 264 s, 1 builds, 0 failed | n/a |
| 3-french | $0.31, 251,343 tokens, 194 s, 1 builds, 0 failed | n/a |
| 4-budget | $0.47, 560,043 tokens, 391 s, 2 builds, 0 failed | n/a |

Runs to check by hand: a shell command names an outside URL, on a host that builds need:

- jeka run 1: `cd /work`
- jeka run 2: `cd /work`
- jeka run 3: `cd /work`
- jeka run 4: `cd /work; ls -l /dev/kvm; free -g|head -2; df -h /work|tail -1`
- jeka run 5: `cd /work`
