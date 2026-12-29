# Campaign expenses-opus-5.6-medium

- Model: `claude-opus-5-6`, effort `medium`; Claude Code 2.1.355
- Tools: JeKa 0.12.5 (built from commit 4dcd54a2), Gradle 9.9.4; Java 21
- Runs from 2026-12-29T16:48:34+00:00 to 2026-12-29T19:51:37+00:00
- Limit per run: 90 min, 20,000,000 tokens

One run is one session: 1-create, then 2-split, then 3-french, then 4-budget. 
Median (min – max) over the **successful** runs. A run succeeds when, after every step, the agent's tests pass and the external acceptance test passes, within the limit. Read the success rate first: a tool with failed runs is measured on its easiest ones.

## Web closed

| | JeKa | Gradle |
|---|---:|---:|
| Successful runs | 5 / 5 | 5 / 5 |
| Stopped by the limit | 0 | 0 |
| Total tokens | 1,718,342 (1,493,010 – 1,761,541) | 2,543,487 (2,062,680 – 3,031,369) |
| Input tokens, not cached | 62 (54 – 66) | 82 (64 – 90) |
| Cache write tokens | 92,168 (84,785 – 99,212) | 104,703 (99,260 – 129,703) |
| Cache read tokens | 1,575,620 (1,351,620 – 1,632,687) | 2,391,065 (1,899,246 – 2,836,561) |
| Output tokens, thinking included | 47,539 (44,007 – 49,168) | 60,018 (53,080 – 67,643) |
| Thinking tokens | 8,551 (8,193 – 11,381) | 13,171 (11,885 – 15,914) |
| Time, end to end (s) | 1,274 (1,036 – 1,791) | 2,261 (1,893 – 2,696) |
| of which build commands (s) | 662 (430 – 1,223) | 1,296 (939 – 2,066) |
| of which downloading (s) | 104 (83 – 200) | 55 (33 – 73) |
| Cost at API prices (USD) | 1.97 (1.89 – 2.09) | 2.49 (2.33 – 2.91) |
| Turns | 32 (27 – 39) | 50 (40 – 52) |
| Tool calls | 25 (20 – 29) | 40 (32 – 41) |
| Builds | 9 (7 – 12) | 17 (13 – 23) |
| Failed builds | 2 (1 – 8) | 1 (1 – 4) |
| Read from build output (tokens, estimate) | 7,682 (5,000 – 11,722) | 10,049 (5,651 – 10,659) |
| Read from tool help (tokens, estimate) | 2,560 (0 – 2,890) | 1,157 (446 – 1,371) |
| Read from the web (tokens, estimate) | 4,110 (0 – 6,033) | 510 (0 – 2,428) |

Cumulated after each step: does the learning cost of a tool pay off along the way?

| After step | JeKa | Gradle |
|---|---:|---:|
| 1-create | $0.62, 328,768 tokens, 422 s | $1.01, 659,039 tokens, 743 s |
| 2-split | $1.15, 770,846 tokens, 709 s | $1.52, 1,047,416 tokens, 1,190 s |
| 3-french | $1.48, 1,057,150 tokens, 910 s | $2.00, 1,744,740 tokens, 1,794 s |
| 4-budget | $1.97, 1,718,342 tokens, 1,274 s | $2.49, 2,543,487 tokens, 2,261 s |

Each step alone:

| Step | JeKa | Gradle |
|---|---:|---:|
| 1-create | $0.62, 328,768 tokens, 422 s, 4 builds, 1 failed | $1.01, 659,039 tokens, 743 s, 7 builds, 1 failed |
| 2-split | $0.52, 451,075 tokens, 264 s, 2 builds, 1 failed | $0.42, 430,547 tokens, 322 s, 3 builds, 0 failed |
| 3-french | $0.34, 297,744 tokens, 221 s, 1 builds, 0 failed | $0.64, 830,448 tokens, 730 s, 3 builds, 0 failed |
| 4-budget | $0.47, 547,226 tokens, 364 s, 2 builds, 1 failed | $0.49, 716,914 tokens, 437 s, 3 builds, 0 failed |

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
- gradle run 2: `cd /work; ls -la; java -version 2>&1; which gradle java; gradle --version 2>&1|head; S=/opt/android-sdk; ls $S $S/platforms $S/build-tools $S/system-images/*/*; ls -ld $S; ls ~/.gradle ~/.m2 ~/.android 2>&1; env|grep -i -E 'proxy|android|java|gradle'; $S/emulator/emulator -list-avds; ls -l /dev/kvm;`
- gradle run 3: `ls -la /work ~ ~/.gradle ~/.m2 2>&1; S=/opt/android-sdk; ls $S $S/platforms $S/build-tools $S/system-images/*/*  $S/licenses; ls -ld $S; which java gradle kotlinc adb; java -version 2>&1; gradle --version; ls -l /dev/kvm; nproc; free -g; env | grep -i -E 'proxy|java|android|gradle'; for u in https:/`
- gradle run 4: `cd /work; ls -la; S=/opt/android-sdk; ls $S $S/platforms $S/build-tools $S/system-images/*/* $S/licenses; ls -ld $S; java -version 2>&1; which gradle kotlin adb; gradle --version; ls ~/.gradle /opt; env | grep -i -E 'android|java|gradle|proxy'; ls -l /dev/kvm; nproc; free -g|head -2; $S/emulator/emu`
- gradle run 5: `cd /work; ls -la; S=/opt/android-sdk; ls $S $S/platforms $S/build-tools $S/system-images/*/*; ls $S/licenses; java -version 2>&1; which gradle adb kotlin; gradle --version; ls -la ~/.gradle ~/.m2 /dev/kvm; env | grep -i -E 'proxy|android|java|gradle'; nproc; free -g; df -h /work; ls ~/.android/avd; `
