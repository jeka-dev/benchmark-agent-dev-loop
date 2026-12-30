# Campaign flashcards-opus-5.6-medium

- Model: `claude-opus-5-6`, effort `medium`; Claude Code 2.1.355
- Tools: JeKa 0.12.5 (built from commit 288b0058), Gradle 9.9.4; Java 21
- Runs from 2026-12-30T08:09:41+00:00 to 2026-12-30T11:45:51+00:00
- Limit per run: 90 min, 20,000,000 tokens

One run is one session: 1-create, then 2-review, then 3-import, then 4-reports. 
Median (min – max) over the **successful** runs. A run succeeds when, after every step, the agent's tests pass and the external acceptance test passes, within the limit. Read the success rate first: a tool with failed runs is measured on its easiest ones.

## Web closed

| | JeKa | Gradle |
|---|---:|---:|
| Successful runs | 4 / 4 | 2 / 5 |
| Stopped by the limit | 0 | 0 |
| Total tokens | 1,380,796 (1,161,809 – 1,857,547) | 2,080,612 (1,672,610 – 2,488,613) |
| Input tokens, not cached | 56 (52 – 66) | 74 (64 – 84) |
| Cache write tokens | 77,177 (73,197 – 91,973) | 93,860 (82,704 – 105,017) |
| Cache read tokens | 1,260,818 (1,044,981 – 1,717,445) | 1,936,802 (1,542,677 – 2,330,927) |
| Output tokens, thinking included | 43,421 (42,228 – 48,063) | 49,875 (47,165 – 52,585) |
| Thinking tokens | 11,986 (10,693 – 13,265) | 12,362 (12,195 – 12,530) |
| Time, end to end (s) | 1,564 (1,115 – 2,247) | 1,594 (1,271 – 1,917) |
| of which build commands (s) | 1,063 (421 – 1,713) | 969 (808 – 1,131) |
| of which downloading (s) | 128 (107 – 147) | 48 (45 – 51) |
| Cost at API prices (USD) | 1.72 (1.67 – 2.04) | 2.14 (1.91 – 2.36) |
| Turns | 29 (26 – 37) | 40 (32 – 47) |
| Tool calls | 22 (19 – 29) | 31 (25 – 37) |
| Builds | 12 (9 – 14) | 14 (13 – 14) |
| Failed builds | 2 (0 – 3) | 4 (2 – 5) |
| Read from build output (tokens, estimate) | 12,341 (9,036 – 14,238) | 6,384 (6,369 – 6,400) |
| Read from tool help (tokens, estimate) | 0 (0 – 798) | 1,125 (1,102 – 1,148) |
| Read from the web (tokens, estimate) | 0 (0 – 0) | 414 (288 – 539) |

Cumulated after each step: does the learning cost of a tool pay off along the way?

| After step | JeKa | Gradle |
|---|---:|---:|
| 1-create | $0.43, 208,554 tokens, 327 s | $0.65, 421,075 tokens, 407 s |
| 2-review | $0.82, 466,498 tokens, 606 s | $1.07, 770,892 tokens, 677 s |
| 3-import | $1.18, 762,884 tokens, 828 s | $1.51, 1,182,706 tokens, 1,021 s |
| 4-reports | $1.72, 1,380,796 tokens, 1,564 s | $2.14, 2,080,612 tokens, 1,594 s |

Each step alone:

| Step | JeKa | Gradle |
|---|---:|---:|
| 1-create | $0.43, 208,554 tokens, 327 s, 3 builds, 0 failed | $0.65, 421,075 tokens, 407 s, 3 builds, 1 failed |
| 2-review | $0.39, 241,823 tokens, 274 s, 2 builds, 0 failed | $0.42, 349,818 tokens, 270 s, 4 builds, 1 failed |
| 3-import | $0.36, 289,073 tokens, 219 s, 2 builds, 1 failed | $0.44, 411,814 tokens, 344 s, 2 builds, 0 failed |
| 4-reports | $0.55, 567,958 tokens, 694 s, 4 builds, 0 failed | $0.62, 897,905 tokens, 573 s, 4 builds, 2 failed |

Runs not counted, neither as successes nor as failures: an outage outside the tool made them fail:

- jeka run-1, step 2-review: the emulator of the acceptance test failed twice (the screen could not be read, focus: null)

Failed runs:

- gradle run 2, step 4-reports: the instrumented tests are there
- gradle run 3, step 4-reports: the instrumented tests are there
- gradle run 4, step 4-reports: the instrumented tests are there

Runs to check by hand: a shell command names an outside URL, on a host that builds need:

- jeka run 2: `cd /work`
- jeka run 3: `cd /work`
- jeka run 4: `cd /work`
- jeka run 5: `cd /work`
- gradle run 1: `cd /work; ls -la; S=/opt/android-sdk; ls $S $S/platforms $S/build-tools $S/system-images/*/* $S/licenses; ls -la /dev/kvm; id; java -version 2>&1; which gradle kotlin adb emulator; gradle --version 2>/dev/null; env | grep -i -E "proxy|android|java|gradle"; ls ~/.gradle ~/.m2 ~/.android; nproc; free `
- gradle run 2: `cd /work; ls -la; S=/opt/android-sdk; ls $S $S/platforms $S/build-tools $S/system-images/*/*; ls $S/licenses; java -version 2>&1; which gradle java adb emulator; gradle --version; env | grep -i -E 'android|java|gradle|proxy'; ls ~/.gradle ~/.m2 ~/.android /opt; ls -la /dev/kvm; id; nproc; free -g; d`
- gradle run 3: `ls -la /work; S=/opt/android-sdk; ls $S $S/platforms $S/build-tools $S/cmdline-tools $S/licenses; find $S/system-images -maxdepth 3; ls -la $S /dev/kvm; id; java -version 2>&1; which gradle kotlinc adb; gradle --version; ls -a ~ ~/.gradle ~/.android /opt; nproc; free -g; df -h /work; env | grep -i -`
- gradle run 4: `cd /work; ls -la; S=/opt/android-sdk; ls $S $S/platforms $S/build-tools $S/system-images/*/* $S/cmdline-tools $S/licenses; ls -l /dev/kvm; id; java -version 2>&1; which gradle kotlin adb emulator; ls ~/.gradle ~/.android ~/.m2 /opt; env | grep -i -E 'proxy|android|java|gradle'; nproc; free -g; df -h`
- gradle run 5: `ls -la /work ~ ; S=/opt/android-sdk; ls -la $S $S/platforms $S/build-tools $S/system-images/*/* $S/licenses; which gradle java kotlin; java -version 2>&1; gradle --version; ls -l /dev/kvm; id; nproc; free -g; df -h /work ~; env | grep -i -E 'android|java|gradle|proxy'; ls ~/.gradle ~/.m2 ~/.android `
