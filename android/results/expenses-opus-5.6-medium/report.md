# Campaign expenses-opus-5.6-medium

- Model: `claude-opus-5-6`, effort `medium`; Claude Code 2.1.355
- Tools: JeKa 0.12.5 (built from commit 4dcd54a2), Gradle 9.9.4; Java 21
- Runs from 2026-12-29T16:48:34+00:00 to 2026-12-29T18:14:20+00:00
- Limit per run: 90 min, 20,000,000 tokens

One run is one session: 1-create, then 2-split, then 3-french, then 4-budget. 
Median (min – max) over the **successful** runs. A run succeeds when, after every step, the agent's tests pass and the external acceptance test passes, within the limit. Read the success rate first: a tool with failed runs is measured on its easiest ones.

## Web closed

| | JeKa | Gradle |
|---|---:|---:|
| Successful runs | 5 / 5 | 2 / 2 |
| Stopped by the limit | 0 | 0 |
| Total tokens | 1,718,342 (1,493,010 – 1,761,541) | 2,237,012 (2,062,680 – 2,411,345) |
| Input tokens, not cached | 62 (54 – 66) | 70 (64 – 76) |
| Cache write tokens | 92,168 (84,785 – 99,212) | 104,640 (104,578 – 104,703) |
| Cache read tokens | 1,575,620 (1,351,620 – 1,632,687) | 2,072,960 (1,899,246 – 2,246,673) |
| Output tokens, thinking included | 47,539 (44,007 – 49,168) | 59,342 (58,667 – 60,018) |
| Thinking tokens | 8,551 (8,193 – 11,381) | 12,870 (12,568 – 13,171) |
| Time, end to end (s) | 1,274 (1,036 – 1,791) | 1,913 (1,893 – 1,932) |
| of which build commands (s) | 662 (430 – 1,223) | 1,118 (939 – 1,296) |
| of which downloading (s) | 104 (83 – 200) | 60 (55 – 65) |
| Cost at API prices (USD) | 1.97 (1.89 – 2.09) | 2.44 (2.39 – 2.49) |
| Turns | 32 (27 – 39) | 43 (40 – 46) |
| Tool calls | 25 (20 – 29) | 34 (32 – 36) |
| Builds | 9 (7 – 12) | 15 (13 – 17) |
| Failed builds | 2 (1 – 8) | 2 (1 – 4) |
| Read from build output (tokens, estimate) | 7,682 (5,000 – 11,722) | 10,354 (10,049 – 10,659) |
| Read from tool help (tokens, estimate) | 2,560 (0 – 2,890) | 1,146 (920 – 1,371) |
| Read from the web (tokens, estimate) | 4,110 (0 – 6,033) | 1,469 (510 – 2,428) |

Cumulated after each step: does the learning cost of a tool pay off along the way?

| After step | JeKa | Gradle |
|---|---:|---:|
| 1-create | $0.62, 328,768 tokens, 422 s | $1.13, 732,690 tokens, 828 s |
| 2-split | $1.15, 770,846 tokens, 709 s | $1.56, 1,164,248 tokens, 1,208 s |
| 3-french | $1.48, 1,057,150 tokens, 910 s | $1.95, 1,575,758 tokens, 1,517 s |
| 4-budget | $1.97, 1,718,342 tokens, 1,274 s | $2.44, 2,237,012 tokens, 1,913 s |

Each step alone:

| Step | JeKa | Gradle |
|---|---:|---:|
| 1-create | $0.62, 328,768 tokens, 422 s, 4 builds, 1 failed | $1.13, 732,690 tokens, 828 s, 8 builds, 2 failed |
| 2-split | $0.52, 451,075 tokens, 264 s, 2 builds, 1 failed | $0.43, 431,558 tokens, 380 s, 3 builds, 0 failed |
| 3-french | $0.34, 297,744 tokens, 221 s, 1 builds, 0 failed | $0.39, 411,510 tokens, 309 s, 2 builds, 0 failed |
| 4-budget | $0.47, 547,226 tokens, 364 s, 2 builds, 1 failed | $0.49, 661,254 tokens, 396 s, 2 builds, 0 failed |

Runs not counted, neither as successes nor as failures: an outage outside the tool made them fail:

- gradle run-2, step 4-budget: the emulator of the acceptance test failed twice (the screen could not be read)
- gradle run-4, step 4-budget: the emulator of the acceptance test failed twice (the screen could not be read)
- gradle run-5, step 4-budget: the emulator of the acceptance test failed twice (the screen could not be read)

Runs to check by hand: a shell command names an outside URL, on a host that builds need:

- jeka run 1: `cd /work`
- jeka run 2: `cd /work; P=com/example/expenses`
- jeka run 3: `cd /work`
- jeka run 4: `cd /work`
- jeka run 5: `cd /work`
- gradle run 1: `cd /work; ls -la; S=/opt/android-sdk; ls $S $S/platforms $S/build-tools $S/system-images/*/* ; which gradle java adb; java -version 2>&1; gradle --version; ls ~/.gradle ~/.m2 ~/.android 2>&1; env | grep -i -E 'proxy|java|gradle|android'; ls -l /dev/kvm; nproc; free -g|head -2; $S/emulator/emulator -`
- gradle run 3: `ls -la /work ~ ~/.gradle ~/.m2 2>&1; S=/opt/android-sdk; ls $S $S/platforms $S/build-tools $S/system-images/*/*  $S/licenses; ls -ld $S; which java gradle kotlinc adb; java -version 2>&1; gradle --version; ls -l /dev/kvm; nproc; free -g; env | grep -i -E 'proxy|java|android|gradle'; for u in https:/`
