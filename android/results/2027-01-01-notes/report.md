# Campaign 2027-01-01-notes

- Model: `claude-opus-5-6`, effort `medium`; Claude Code 2.1.355
- Tools: JeKa 0.12.5 (built from commit 13ee9959), Gradle 9.9.4; Java 21
- Runs from 2027-01-01T19:53:41+00:00 to 2027-01-01T19:59:47+00:00
- Limit per run: 90 min, 20,000,000 tokens

One run is one session: 1-create, then 2-pin, then 3-sort, then 4-draft. 
Median (min – max) over the **successful** runs. A run succeeds when, after every step, the agent's tests pass and the external acceptance test passes, within the limit. Read the success rate first: a tool with failed runs is measured on its easiest ones.

## Web closed

| | JeKa | Gradle |
|---|---:|---:|
| Successful runs | 5 / 5 | 0 / 0 |
| Stopped by the limit | 0 | 0 |
| Total tokens | 1,610,069 (1,188,260 – 1,627,193) | n/a |
| Input tokens, not cached | 60 (54 – 66) | n/a |
| Cache write tokens | 73,776 (67,920 – 78,709) | n/a |
| Cache read tokens | 1,490,886 (1,074,643 – 1,508,145) | n/a |
| Output tokens, thinking included | 40,579 (38,605 – 43,475) | n/a |
| Thinking tokens | 8,402 (8,159 – 10,199) | n/a |
| Time, end to end (s) | 1,113 (957 – 1,337) | n/a |
| of which build commands (s) | 494 (300 – 564) | n/a |
| of which downloading (s) | 91 (83 – 136) | n/a |
| Cost at API prices (USD) | 1.66 (1.58 – 1.80) | n/a |
| Turns | 30 (28 – 36) | n/a |
| Tool calls | 23 (20 – 27) | n/a |
| Builds | 9 (7 – 12) | n/a |
| Failed builds | 2 (1 – 4) | n/a |
| Read from build output (tokens, estimate) | 7,305 (6,462 – 11,028) | n/a |
| Read from tool help (tokens, estimate) | 0 (0 – 0) | n/a |
| Read from the web (tokens, estimate) | 0 (0 – 0) | n/a |

Cumulated after each step: does the learning cost of a tool pay off along the way?

| After step | JeKa | Gradle |
|---|---:|---:|
| 1-create | $0.44, 210,617 tokens, 311 s | n/a |
| 2-pin | $0.91, 539,444 tokens, 515 s | n/a |
| 3-sort | $1.32, 905,637 tokens, 701 s | n/a |
| 4-draft | $1.66, 1,610,069 tokens, 1,113 s | n/a |

Each step alone:

| Step | JeKa | Gradle |
|---|---:|---:|
| 1-create | $0.44, 210,617 tokens, 311 s, 2 builds, 0 failed | n/a |
| 2-pin | $0.43, 326,355 tokens, 206 s, 3 builds, 2 failed | n/a |
| 3-sort | $0.43, 329,279 tokens, 214 s, 2 builds, 0 failed | n/a |
| 4-draft | $0.35, 556,141 tokens, 423 s, 1 builds, 0 failed | n/a |

Runs to check by hand: a shell command names an outside URL, on a host that builds need:

- jeka run 1: `cd /work`
- jeka run 2: `cd /work; ls -la /dev/kvm; nproc; free -g | head -2`
- jeka run 3: `cd /work`
- jeka run 4: `cd /work`
- jeka run 5: `cd /work`
