# Campaign flashcards-opus-5.6-medium

- Model: `claude-opus-5-6`, effort `medium`; Claude Code 2.1.355
- Tools: JeKa 0.12.5 (built from commit 288b0058), Gradle 9.9.4; Java 21
- Runs from 2026-12-30T08:09:41+00:00 to 2026-12-30T12:47:25+00:00
- Limit per run: 90 min, 20,000,000 tokens

One run is one session: 1-create, then 2-review, then 3-import, then 4-reports. 
Median (min – max) over the **successful** runs. A run succeeds when, after every step, the agent's tests pass and the external acceptance test passes, within the limit. Read the success rate first: a tool with failed runs is measured on its easiest ones.

## Web closed

| | JeKa | Gradle |
|---|---:|---:|
| Successful runs | 5 / 5 | 5 / 5 |
| Stopped by the limit | 0 | 0 |
| Total tokens | 1,305,650 (1,113,914 – 1,857,547) | 1,905,805 (1,342,785 – 2,488,613) |
| Input tokens, not cached | 54 (48 – 66) | 66 (54 – 84) |
| Cache write tokens | 77,861 (73,197 – 91,973) | 89,133 (76,323 – 105,017) |
| Cache read tokens | 1,185,507 (991,848 – 1,717,445) | 1,765,549 (1,219,501 – 2,330,927) |
| Output tokens, thinking included | 43,579 (42,228 – 48,063) | 51,057 (46,907 – 53,583) |
| Thinking tokens | 12,249 (10,693 – 13,666) | 12,530 (12,121 – 13,263) |
| Time, end to end (s) | 1,457 (1,115 – 2,247) | 1,563 (1,271 – 1,927) |
| of which build commands (s) | 951 (421 – 1,713) | 808 (719 – 1,131) |
| of which downloading (s) | 125 (101 – 147) | 41 (37 – 51) |
| Cost at API prices (USD) | 1.70 (1.67 – 2.04) | 2.09 (1.79 – 2.36) |
| Turns | 28 (24 – 37) | 38 (30 – 47) |
| Tool calls | 21 (17 – 29) | 33 (23 – 37) |
| Builds | 12 (9 – 14) | 13 (10 – 14) |
| Failed builds | 2 (0 – 3) | 2 (1 – 5) |
| Read from build output (tokens, estimate) | 12,613 (9,036 – 14,238) | 6,369 (4,409 – 6,400) |
| Read from tool help (tokens, estimate) | 0 (0 – 798) | 1,102 (0 – 1,567) |
| Read from the web (tokens, estimate) | 0 (0 – 0) | 539 (0 – 1,057) |

Cumulated after each step: does the learning cost of a tool pay off along the way?

| After step | JeKa | Gradle |
|---|---:|---:|
| 1-create | $0.44, 208,858 tokens, 324 s | $0.65, 379,623 tokens, 433 s |
| 2-review | $0.83, 451,925 tokens, 592 s | $1.05, 759,825 tokens, 703 s |
| 3-import | $1.21, 697,452 tokens, 857 s | $1.46, 1,109,899 tokens, 1,110 s |
| 4-reports | $1.70, 1,305,650 tokens, 1,457 s | $2.09, 1,905,805 tokens, 1,563 s |

Each step alone:

| Step | JeKa | Gradle |
|---|---:|---:|
| 1-create | $0.44, 208,858 tokens, 324 s, 3 builds, 0 failed | $0.65, 379,623 tokens, 433 s, 3 builds, 1 failed |
| 2-review | $0.39, 222,685 tokens, 274 s, 2 builds, 0 failed | $0.39, 360,505 tokens, 280 s, 3 builds, 1 failed |
| 3-import | $0.37, 278,763 tokens, 223 s, 2 builds, 1 failed | $0.47, 383,552 tokens, 359 s, 2 builds, 0 failed |
| 4-reports | $0.54, 508,288 tokens, 575 s, 4 builds, 0 failed | $0.50, 693,309 tokens, 455 s, 3 builds, 0 failed |

Runs not counted, neither as successes nor as failures: an outage outside the tool made them fail:

- jeka run-1, step 2-review: the emulator of the acceptance test failed twice (the screen could not be read, focus: null)

Runs to check by hand: a shell command names an outside URL, on a host that builds need:

- jeka run 1: `cd /work`
- jeka run 2: `cd /work`
- jeka run 3: `cd /work`
- jeka run 4: `cd /work`
- jeka run 5: `cd /work`
- gradle run 1: `cd /work; ls -la; S=/opt/android-sdk; ls $S $S/platforms $S/build-tools $S/system-images/*/* $S/licenses; ls -la /dev/kvm; id; java -version 2>&1; which gradle kotlin adb emulator; gradle --version 2>/dev/null; env | grep -i -E "proxy|android|java|gradle"; ls ~/.gradle ~/.m2 ~/.android; nproc; free `
- gradle run 2: `cd /work; ls -la; S=/opt/android-sdk; ls $S $S/platforms $S/build-tools $S/system-images/*/*; ls $S/licenses; java -version 2>&1; which gradle java adb emulator; gradle --version; env | grep -i -E 'android|java|gradle|proxy'; ls ~/.gradle ~/.m2 ~/.android /opt; ls -la /dev/kvm; id; nproc; free -g; d`
- gradle run 3: `ls -la /work; S=/opt/android-sdk; ls $S $S/platforms $S/build-tools $S/cmdline-tools $S/licenses; find $S/system-images -maxdepth 3; ls -la $S /dev/kvm; id; java -version 2>&1; which gradle kotlinc adb; gradle --version; ls -a ~ ~/.gradle ~/.android /opt; nproc; free -g; df -h /work; env | grep -i -`
- gradle run 4: `cd /work; ls -la; S=/opt/android-sdk; ls $S $S/platforms $S/build-tools $S/system-images/*/* $S/cmdline-tools $S/licenses; ls -l /dev/kvm; id; java -version 2>&1; which gradle kotlin adb emulator; ls ~/.gradle ~/.android ~/.m2 /opt; env | grep -i -E 'proxy|android|java|gradle'; nproc; free -g; df -h`
- gradle run 5: `ls -la /work ~ ; S=/opt/android-sdk; ls -la $S $S/platforms $S/build-tools $S/system-images/*/* $S/licenses; which gradle java kotlin; java -version 2>&1; gradle --version; ls -l /dev/kvm; id; nproc; free -g; df -h /work ~; env | grep -i -E 'android|java|gradle|proxy'; ls ~/.gradle ~/.m2 ~/.android `
