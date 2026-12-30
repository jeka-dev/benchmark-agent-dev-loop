# Campaign all-notes-opus-5.6-medium

- Model: `claude-opus-5-6`, effort `medium`; Claude Code 2.1.355
- Tools: JeKa 0.12.5 (built from commit c3d9e367), Gradle 9.9.4; Java 21
- Runs from 2026-12-30T22:42:09+00:00 to 2026-12-30T22:52:42+00:00
- Limit per run: 90 min, 20,000,000 tokens

One run is one session: 1-create, then 2-pin, then 3-sort, then 4-draft. 
Median (min – max) over the **successful** runs. A run succeeds when, after every step, the agent's tests pass and the external acceptance test passes, within the limit. Read the success rate first: a tool with failed runs is measured on its easiest ones.

## Web closed

| | JeKa | Gradle |
|---|---:|---:|
| Successful runs | 5 / 5 | 0 / 0 |
| Stopped by the limit | 0 | 0 |
| Total tokens | 1,683,413 (1,373,358 – 1,894,988) | n/a |
| Input tokens, not cached | 66 (56 – 70) | n/a |
| Cache write tokens | 74,827 (70,424 – 82,047) | n/a |
| Cache read tokens | 1,570,188 (1,260,082 – 1,768,040) | n/a |
| Output tokens, thinking included | 44,831 (42,580 – 47,689) | n/a |
| Thinking tokens | 9,097 (8,808 – 9,596) | n/a |
| Time, end to end (s) | 1,290 (1,154 – 1,812) | n/a |
| of which build commands (s) | 586 (502 – 707) | n/a |
| of which downloading (s) | 116 (100 – 161) | n/a |
| Cost at API prices (USD) | 1.82 (1.67 – 1.91) | n/a |
| Turns | 34 (28 – 37) | n/a |
| Tool calls | 26 (21 – 29) | n/a |
| Builds | 10 (6 – 13) | n/a |
| Failed builds | 2 (1 – 3) | n/a |
| Read from build output (tokens, estimate) | 7,420 (5,036 – 9,697) | n/a |
| Read from tool help (tokens, estimate) | 0 (0 – 0) | n/a |
| Read from the web (tokens, estimate) | 0 (0 – 1,998) | n/a |

Cumulated after each step: does the learning cost of a tool pay off along the way?

| After step | JeKa | Gradle |
|---|---:|---:|
| 1-create | $0.49, 294,841 tokens, 380 s | n/a |
| 2-pin | $0.94, 585,598 tokens, 641 s | n/a |
| 3-sort | $1.38, 962,884 tokens, 856 s | n/a |
| 4-draft | $1.82, 1,683,413 tokens, 1,290 s | n/a |

Each step alone:

| Step | JeKa | Gradle |
|---|---:|---:|
| 1-create | $0.49, 294,841 tokens, 380 s, 3 builds, 0 failed | n/a |
| 2-pin | $0.41, 297,496 tokens, 222 s, 3 builds, 1 failed | n/a |
| 3-sort | $0.44, 380,884 tokens, 288 s, 2 builds, 0 failed | n/a |
| 4-draft | $0.39, 651,961 tokens, 434 s, 2 builds, 0 failed | n/a |

Runs to check by hand: a shell command names an outside URL, on a host that builds need:

- jeka run 1: `cd /work; P=src/main/kotlin/com/example/notes; T=src/test/kotlin/com/example/notes; R=src/main/res`
- jeka run 2: `cd /work`
- jeka run 3: `cd /work; ls -la /dev/kvm; nproc; free -g | head -2`
- jeka run 4: `cd /work`
- jeka run 5: `cd /work`
