# Campaign android-opus-5.6-medium

- Model: `claude-opus-5-6`, effort `medium`; Claude Code 2.1.355
- Tools: JeKa 0.12.6 (built from commit fb562c70), Gradle 9.9.4; Java 21
- Runs from 2026-12-28T13:44:55+00:00 to 2026-12-28T15:33:07+00:00
- Limit per run: 90 min, 20,000,000 tokens

One run is one session: 1-create, then 2-pin, then 3-sort, then 4-draft. 
Median (min – max) over the **successful** runs. A run succeeds when, after every step, the agent's tests pass and the external acceptance test passes, within the limit. Read the success rate first: a tool with failed runs is measured on its easiest ones.

## Web closed

| | JeKa | Gradle |
|---|---:|---:|
| Successful runs | 5 / 5 | 3 / 5 |
| Stopped by the limit | 0 | 0 |
| Total tokens | 3,124,242 (1,931,397 – 3,562,575) | 1,883,805 (1,527,513 – 1,932,627) |
| Input tokens, not cached | 86 (62 – 90) | 60 (56 – 70) |
| Cache write tokens | 111,429 (91,590 – 126,614) | 83,447 (65,778 – 87,154) |
| Cache read tokens | 2,962,078 (1,792,188 – 3,386,025) | 1,747,104 (1,415,302 – 1,796,790) |
| Output tokens, thinking included | 49,268 (40,267 – 50,647) | 48,613 (46,377 – 53,194) |
| Thinking tokens | 9,517 (8,053 – 9,877) | 9,519 (7,724 – 11,743) |
| Time, end to end (s) | 1,819 (1,461 – 2,308) | 1,442 (1,148 – 2,292) |
| of which build commands (s) | 778 (496 – 1,223) | 830 (495 – 1,499) |
| of which downloading (s) | 153 (139 – 215) | 64 (56 – 91) |
| Cost at API prices (USD) | 2.50 (1.92 – 2.69) | 2.03 (1.74 – 2.08) |
| Turns | 48 (33 – 57) | 36 (35 – 39) |
| Tool calls | 39 (27 – 48) | 31 (29 – 32) |
| Builds | 16 (8 – 19) | 14 (10 – 15) |
| Failed builds | 1 (0 – 4) | 3 (0 – 3) |
| Read from build output (tokens, estimate) | 11,619 (6,383 – 17,985) | 4,452 (1,935 – 7,139) |
| Read from tool help (tokens, estimate) | 5,309 (4,944 – 6,036) | 1,082 (1,042 – 2,204) |
| Read from the web (tokens, estimate) | 481 (258 – 3,167) | 454 (330 – 810) |

Cumulated after each step: does the learning cost of a tool pay off along the way?

| After step | JeKa | Gradle |
|---|---:|---:|
| 1-create | $0.84, 571,941 tokens, 461 s | $0.73, 381,703 tokens, 593 s |
| 2-pin | $1.34, 1,238,157 tokens, 822 s | $1.13, 718,695 tokens, 832 s |
| 3-sort | $1.99, 2,106,775 tokens, 1,187 s | $1.70, 1,371,523 tokens, 1,139 s |
| 4-draft | $2.50, 3,124,242 tokens, 1,819 s | $2.03, 1,883,805 tokens, 1,442 s |

Each step alone:

| Step | JeKa | Gradle |
|---|---:|---:|
| 1-create | $0.84, 571,941 tokens, 461 s, 5 builds, 0 failed | $0.73, 381,703 tokens, 593 s, 5 builds, 1 failed |
| 2-pin | $0.53, 653,762 tokens, 339 s, 3 builds, 0 failed | $0.38, 298,115 tokens, 239 s, 2 builds, 0 failed |
| 3-sort | $0.58, 712,009 tokens, 308 s, 4 builds, 1 failed | $0.48, 455,307 tokens, 307 s, 4 builds, 0 failed |
| 4-draft | $0.48, 959,516 tokens, 632 s, 2 builds, 0 failed | $0.31, 512,282 tokens, 303 s, 2 builds, 0 failed |

Failed runs:

- gradle run 2, step 1-create: no debug APK
- gradle run 4, step 3-sort: the notes of the version before are kept by the update

Runs to check by hand: a shell command names an outside URL, on a host that builds need:

- jeka run 1: `g=https://dl.google.com/android/maven2; for a in androidx/room/room-runtime androidx/activity/activity-compose androidx/compose/material3/material3 androidx/compose/ui/ui androidx/lifecycle/lifecycle-viewmodel-compose; do echo "$a: $(curl -s $g/$a/maven-metadata.xml | grep -oP '(?<=<version>)[0-9.]+`
- jeka run 2: `R=https://dl.google.com/android/maven2/androidx; for a in room/room-compiler room/room-runtime activity/activity-compose compose/material3/material3 compose/ui/ui lifecycle/lifecycle-viewmodel-compose sqlite/sqlite-bundled test/core; do g=$(echo $a|tr / /); echo "$a: $(curl -s $R/$a/maven-metadata.x`
- jeka run 3: `for u in https://dl.google.com/android/maven2/androidx/room/group-index.xml https://dl.google.com/android/maven2/androidx/activity/group-index.xml https://dl.google.com/android/maven2/androidx/lifecycle/group-index.xml https://dl.google.com/android/maven2/androidx/compose/material3/group-index.xml h`
- jeka run 4: `cat ~/.jeka/global.properties; find ~/.jeka /opt/jeka -maxdepth 9 | grep -v '/doc' | head -60; ls -l /dev/kvm; id`
- jeka run 5: `cat ~/.jeka/global.properties; find ~/.jeka /opt/jeka -maxdepth 5 | head -80; cd /work; time jeka --version; ls -la /dev/kvm; for u in androidx/compose/material3/material3 androidx/room/room-compiler androidx/activity/activity-compose androidx/lifecycle/lifecycle-viewmodel-compose androidx/compose/u`
- gradle run 1: `cd /work; ls -la; S=/opt/android-sdk; ls $S $S/platforms $S/build-tools $S/system-images/*/* $S/licenses; java -version 2>&1; which gradle && gradle --version; ls ~/.gradle ~/.m2 ~/.android 2>&1; env | grep -i -E 'proxy|android|java|gradle'; ls -l /dev/kvm; nproc; free -g|head -2; $S/emulator/emulat`
- gradle run 2: `cd /work; ls -la; S=/opt/android-sdk; ls $S $S/platforms $S/build-tools $S/system-images/*/* $S/licenses; java -version 2>&1; which gradle kotlinc adb; gradle --version; ls ~/.gradle ~/.android ~/.android/avd ~/.m2; env | grep -i -E 'android|java|gradle|proxy'; ls -l /dev/kvm; nproc; free -g|head -2`
- gradle run 3: `cd /work; ls -la; ls /opt/android-sdk /opt/android-sdk/{platforms,build-tools,system-images/*/*,licenses}; java -version 2>&1; which gradle kotlinc adb; gradle --version; ls ~/.gradle ~/.m2 /opt; ls -la /dev/kvm; nproc; free -g; env | grep -i -E 'proxy|android|java|gradle'; for u in https://services`
- gradle run 4: `ls -la /work; S=/opt/android-sdk; ls $S $S/platforms $S/build-tools $S/system-images/*/*; java -version 2>&1; which gradle kotlin; gradle --version; env | grep -i -E 'android|java|gradle|proxy'; ls ~/.gradle ~/.m2 ~/.android; ls -la /dev/kvm; nproc; free -g; M=https://dl.google.com/dl/android/maven2`
- gradle run 5: `ls -la /work ~ ~/.gradle ~/.m2 2>&1; S=/opt/android-sdk; ls $S $S/platforms $S/build-tools $S/system-images/*/*; ls -ld $S; java -version 2>&1; which gradle kotlinc; gradle --version; env | grep -i -E 'proxy|android|java|gradle'; ls -la /dev/kvm; nproc; free -g; $S/emulator/emulator -list-avds`
