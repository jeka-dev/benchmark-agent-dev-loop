# Campaign notes-opus-5.6-medium-3

- Model: `claude-opus-5-6`, effort `medium`; Claude Code 2.1.355
- Tools: JeKa 0.12.5 (built from commit 4dcd54a2), Gradle 9.9.4; Java 21
- Runs from 2026-12-29T22:01:33+00:00 to 2026-12-29T23:23:01+00:00
- Limit per run: 90 min, 20,000,000 tokens

One run is one session: 1-create, then 2-pin, then 3-sort, then 4-draft. 
Median (min – max) over the **successful** runs. A run succeeds when, after every step, the agent's tests pass and the external acceptance test passes, within the limit. Read the success rate first: a tool with failed runs is measured on its easiest ones.

## Web closed

| | JeKa | Gradle |
|---|---:|---:|
| Successful runs | 5 / 5 | 5 / 5 |
| Stopped by the limit | 0 | 0 |
| Total tokens | 1,703,804 (1,313,079 – 1,853,495) | 2,217,808 (2,143,498 – 2,329,687) |
| Input tokens, not cached | 62 (54 – 70) | 70 (64 – 74) |
| Cache write tokens | 76,473 (72,749 – 89,011) | 93,158 (79,295 – 108,133) |
| Cache read tokens | 1,569,275 (1,194,624 – 1,732,507) | 2,073,970 (1,994,797 – 2,161,545) |
| Output tokens, thinking included | 44,497 (43,224 – 46,139) | 51,895 (48,403 – 59,937) |
| Thinking tokens | 9,175 (8,443 – 11,144) | 11,082 (9,742 – 13,339) |
| Time, end to end (s) | 1,351 (1,286 – 1,724) | 1,598 (1,500 – 2,275) |
| of which build commands (s) | 842 (572 – 1,081) | 693 (620 – 1,387) |
| of which downloading (s) | 118 (109 – 135) | 58 (51 – 73) |
| Cost at API prices (USD) | 1.85 (1.72 – 1.94) | 2.21 (2.02 – 2.50) |
| Turns | 32 (27 – 36) | 47 (40 – 47) |
| Tool calls | 24 (20 – 28) | 39 (32 – 43) |
| Builds | 11 (9 – 17) | 12 (10 – 13) |
| Failed builds | 3 (2 – 5) | 3 (2 – 4) |
| Read from build output (tokens, estimate) | 9,177 (7,322 – 16,583) | 5,382 (2,260 – 7,445) |
| Read from tool help (tokens, estimate) | 0 (0 – 0) | 796 (0 – 1,405) |
| Read from the web (tokens, estimate) | 0 (0 – 0) | 1,147 (147 – 4,332) |

Cumulated after each step: does the learning cost of a tool pay off along the way?

| After step | JeKa | Gradle |
|---|---:|---:|
| 1-create | $0.62, 270,601 tokens, 504 s | $0.83, 535,253 tokens, 530 s |
| 2-pin | $1.07, 607,628 tokens, 708 s | $1.31, 889,609 tokens, 818 s |
| 3-sort | $1.50, 968,780 tokens, 918 s | $1.78, 1,368,455 tokens, 1,140 s |
| 4-draft | $1.85, 1,703,804 tokens, 1,351 s | $2.21, 2,217,808 tokens, 1,598 s |

Each step alone:

| Step | JeKa | Gradle |
|---|---:|---:|
| 1-create | $0.62, 270,601 tokens, 504 s, 5 builds, 0 failed | $0.83, 535,253 tokens, 530 s, 4 builds, 1 failed |
| 2-pin | $0.42, 337,027 tokens, 206 s, 2 builds, 1 failed | $0.44, 370,235 tokens, 289 s, 2 builds, 1 failed |
| 3-sort | $0.42, 361,152 tokens, 206 s, 2 builds, 0 failed | $0.46, 464,536 tokens, 321 s, 2 builds, 0 failed |
| 4-draft | $0.42, 656,512 tokens, 527 s, 3 builds, 1 failed | $0.43, 775,043 tokens, 489 s, 2 builds, 1 failed |

Runs to check by hand: a shell command names an outside URL, on a host that builds need:

- jeka run 1: `cd /work`
- jeka run 2: `cd /work`
- jeka run 3: `cd /work`
- jeka run 4: `cd /work`
- jeka run 5: `cd /work`
- gradle run 1: `ls -la /work ~ ~/.gradle /opt 2>&1; S=/opt/android-sdk; ls $S $S/platforms $S/build-tools $S/system-images/*/* $S/licenses; java -version 2>&1; which gradle kotlinc adb; env | grep -i -E 'proxy|java|android|gradle'; ls -l /dev/kvm; nproc; free -g|head -2; ls ~/.android/avd; ls -ld $S; id`
- gradle run 2: `cd /work; ls -la; S=/opt/android-sdk; ls $S $S/platforms $S/build-tools $S/system-images/*/* $S/licenses; java -version 2>&1; which gradle && gradle --version; env | grep -i -E 'proxy|java|android|gradle'; ls ~/.gradle ~/.m2 ~/.android/avd 2>&1; ls -l /dev/kvm; nproc; free -g|head -2`
- gradle run 3: `m=https://dl.google.com/dl/android/maven2`
- gradle run 4: `ls -la /work ~ ~/.gradle ~/.m2 2>&1 | head -50; S=/opt/android-sdk; ls $S $S/platforms $S/build-tools $S/system-images/*/*; ls -ld $S; java -version 2>&1; which gradle kotlin adb; ls /opt; ls -l /dev/kvm; env | grep -i -E 'proxy|android|java|gradle'; nproc; free -g; df -h /work; for u in com/android`
- gradle run 5: `cd /work; ls -la; S=/opt/android-sdk; ls $S $S/platforms $S/build-tools $S/system-images/*/* $S/licenses; java -version 2>&1; which gradle kotlinc adb; gradle --version; ls ~/.gradle ~/.m2 ~/.android /opt; env | grep -i -E 'android|java|gradle|proxy'; ls -l /dev/kvm; nproc; free -g; $S/emulator/emul`
