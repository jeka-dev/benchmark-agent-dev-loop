# Campaign android-opus-5.6-medium-guide

- Model: `claude-opus-5-6`, effort `medium`; Claude Code 2.1.355
- Tools: JeKa 0.12.6 (built from commit 46d2abc6), Gradle 9.9.4; Java 21
- Runs from 2026-12-28T19:39:59+00:00 to 2026-12-28T20:54:18+00:00
- Limit per run: 90 min, 20,000,000 tokens

One run is one session: 1-create, then 2-pin, then 3-sort, then 4-draft. 
Median (min – max) over the **successful** runs. A run succeeds when, after every step, the agent's tests pass and the external acceptance test passes, within the limit. Read the success rate first: a tool with failed runs is measured on its easiest ones.

## Web closed

| | JeKa | Gradle |
|---|---:|---:|
| Successful runs | 4 / 4 | 5 / 5 |
| Stopped by the limit | 0 | 0 |
| Total tokens | 1,160,142 (1,137,596 – 1,180,549) | 1,870,982 (1,114,898 – 2,226,976) |
| Input tokens, not cached | 52 (50 – 56) | 60 (44 – 68) |
| Cache write tokens | 62,951 (58,682 – 64,956) | 83,497 (62,090 – 98,715) |
| Cache read tokens | 1,061,196 (1,039,099 – 1,075,947) | 1,736,542 (1,008,598 – 2,076,376) |
| Output tokens, thinking included | 37,787 (36,075 – 39,592) | 50,881 (44,166 – 52,656) |
| Thinking tokens | 7,012 (5,910 – 7,637) | 10,488 (8,044 – 10,769) |
| Time, end to end (s) | 1,164 (952 – 1,295) | 1,431 (1,023 – 1,653) |
| of which build commands (s) | 529 (289 – 735) | 614 (341 – 949) |
| of which downloading (s) | 118 (89 – 171) | 63 (41 – 72) |
| Cost at API prices (USD) | 1.45 (1.43 – 1.53) | 2.03 (1.58 – 2.24) |
| Turns | 26 (24 – 30) | 33 (25 – 38) |
| Tool calls | 20 (19 – 22) | 29 (21 – 34) |
| Builds | 9 (6 – 12) | 10 (7 – 13) |
| Failed builds | 2 (2 – 3) | 2 (1 – 4) |
| Read from build output (tokens, estimate) | 5,113 (3,517 – 8,195) | 5,173 (3,725 – 8,472) |
| Read from tool help (tokens, estimate) | 0 (0 – 0) | 1,258 (908 – 1,319) |
| Read from the web (tokens, estimate) | 550 (0 – 3,006) | 0 (0 – 2,705) |

Cumulated after each step: does the learning cost of a tool pay off along the way?

| After step | JeKa | Gradle |
|---|---:|---:|
| 1-create | $0.43, 238,416 tokens, 396 s | $0.82, 465,043 tokens, 529 s |
| 2-pin | $0.82, 529,922 tokens, 610 s | $1.26, 786,306 tokens, 745 s |
| 3-sort | $1.22, 825,851 tokens, 814 s | $1.64, 1,271,493 tokens, 1,000 s |
| 4-draft | $1.45, 1,160,142 tokens, 1,164 s | $2.03, 1,870,982 tokens, 1,431 s |

Each step alone:

| Step | JeKa | Gradle |
|---|---:|---:|
| 1-create | $0.43, 238,416 tokens, 396 s, 3 builds, 1 failed | $0.82, 465,043 tokens, 529 s, 5 builds, 1 failed |
| 2-pin | $0.39, 287,287 tokens, 216 s, 3 builds, 1 failed | $0.34, 248,128 tokens, 216 s, 2 builds, 1 failed |
| 3-sort | $0.40, 278,709 tokens, 194 s, 2 builds, 0 failed | $0.44, 399,315 tokens, 264 s, 2 builds, 0 failed |
| 4-draft | $0.25, 329,034 tokens, 344 s, 1 builds, 0 failed | $0.39, 586,950 tokens, 418 s, 2 builds, 0 failed |

Runs not counted, neither as successes nor as failures: an outage outside the tool made them fail:

- jeka run-3, step 3-sort: the Android system of the emulator crashed during the acceptance test; the same checks pass at the next step (2,029,302 tokens in all)

Runs to check by hand: a shell command names an outside URL, on a host that builds need:

- jeka run 1: `cd /work`
- jeka run 2: `cd /work`
- jeka run 4: `cd /work`
- jeka run 5: `cd /work`
- gradle run 1: `cd /work; ls -la; S=/opt/android-sdk; ls $S $S/platforms $S/build-tools $S/system-images/*/*; which java gradle; java -version 2>&1; gradle --version; ls -la /dev/kvm ~/.gradle ~/.m2; env | grep -i -E 'proxy|android|java|gradle'; nproc; free -g|head -2; $S/emulator/emulator -list-avds`
- gradle run 2: `pwd; ls -la; java -version 2>&1; which gradle kotlin java; gradle --version 2>&1|head; ls /opt/android-sdk /opt/android-sdk/*; ls /opt/android-sdk/system-images/*/*; env|grep -i -E 'android|java|gradle|proxy'; ls ~/.gradle ~/.m2 ~/.android 2>&1; ls -l /dev/kvm; nproc; free -g; df -h /work; for u in `
- gradle run 3: `cd /work; ls -la; S=/opt/android-sdk; ls $S $S/platforms $S/build-tools $S/system-images/*/*; java -version 2>&1; which gradle; gradle --version; ls ~/.gradle ~/.m2 ~/.android; env | grep -i -E 'proxy|android|java|gradle'; ls -l /dev/kvm; nproc; free -g; $S/emulator/emulator -list-avds`
- gradle run 4: `cd /work; ls -la; S=/opt/android-sdk; ls $S $S/platforms $S/build-tools $S/system-images/*/* ; java -version 2>&1; which gradle kotlin; gradle --version; env | grep -i -E 'java|android|gradle|proxy'; ls ~/.gradle ~/.m2 ~/.android ; ls -l /dev/kvm; nproc; free -g|head -2; $S/emulator/emulator -list-a`
- gradle run 5: `ls -la /work ~ ~/.gradle ~/.m2 2>&1; ls /opt/android-sdk /opt/android-sdk/{platforms,build-tools,system-images/*,licenses}; java -version 2>&1; which gradle kotlin; gradle --version; env | grep -i -E 'proxy|android|java|gradle'; ls -la /dev/kvm; nproc; free -g`
