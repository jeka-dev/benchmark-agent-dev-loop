# Campaign weather-opus-5.6-medium-2

- Model: `claude-opus-5-6`, effort `medium`; Claude Code 2.1.355
- Tools: JeKa 0.12.5 (built from commit 4dcd54a2), Gradle 9.9.4; Java 21
- Runs from 2026-12-29T20:17:45+00:00 to 2026-12-29T21:21:10+00:00
- Limit per run: 90 min, 20,000,000 tokens

One run is one session: 1-create, then 2-editions, then 3-release, then 4-offline. 
Median (min – max) over the **successful** runs. A run succeeds when, after every step, the agent's tests pass and the external acceptance test passes, within the limit. Read the success rate first: a tool with failed runs is measured on its easiest ones.

## Web closed

| | JeKa | Gradle |
|---|---:|---:|
| Successful runs | 4 / 5 | 5 / 5 |
| Stopped by the limit | 0 | 0 |
| Total tokens | 1,319,072 (1,232,454 – 1,669,047) | 1,341,147 (1,236,329 – 2,014,013) |
| Input tokens, not cached | 54 (52 – 64) | 56 (50 – 76) |
| Cache write tokens | 72,074 (61,355 – 78,868) | 66,638 (62,680 – 78,496) |
| Cache read tokens | 1,210,922 (1,137,144 – 1,551,463) | 1,233,379 (1,134,114 – 1,894,182) |
| Output tokens, thinking included | 36,022 (33,901 – 38,652) | 40,583 (39,485 – 41,259) |
| Thinking tokens | 6,684 (5,795 – 7,508) | 7,721 (7,212 – 8,089) |
| Time, end to end (s) | 1,158 (986 – 1,398) | 1,195 (1,072 – 1,768) |
| of which build commands (s) | 616 (471 – 1,005) | 485 (358 – 921) |
| of which downloading (s) | 85 (69 – 105) | 54 (38 – 59) |
| Cost at API prices (USD) | 1.54 (1.40 – 1.71) | 1.60 (1.52 – 1.83) |
| Turns | 28 (26 – 36) | 33 (29 – 45) |
| Tool calls | 20 (20 – 28) | 29 (24 – 36) |
| Builds | 10 (9 – 13) | 10 (5 – 13) |
| Failed builds | 2 (1 – 2) | 3 (2 – 4) |
| Read from build output (tokens, estimate) | 8,938 (6,723 – 12,085) | 5,273 (2,276 – 6,064) |
| Read from tool help (tokens, estimate) | 3,111 (545 – 4,034) | 950 (646 – 998) |
| Read from the web (tokens, estimate) | 0 (0 – 0) | 0 (0 – 493) |

Cumulated after each step: does the learning cost of a tool pay off along the way?

| After step | JeKa | Gradle |
|---|---:|---:|
| 1-create | $0.67, 371,264 tokens, 319 s | $0.66, 358,763 tokens, 402 s |
| 2-editions | $0.98, 633,951 tokens, 515 s | $0.98, 651,027 tokens, 556 s |
| 3-release | $1.21, 965,626 tokens, 823 s | $1.20, 922,976 tokens, 821 s |
| 4-offline | $1.54, 1,319,072 tokens, 1,158 s | $1.60, 1,341,147 tokens, 1,195 s |

Each step alone:

| Step | JeKa | Gradle |
|---|---:|---:|
| 1-create | $0.67, 371,264 tokens, 319 s, 4 builds, 1 failed | $0.66, 358,763 tokens, 402 s, 3 builds, 1 failed |
| 2-editions | $0.30, 267,155 tokens, 188 s, 2 builds, 0 failed | $0.30, 295,686 tokens, 196 s, 2 builds, 0 failed |
| 3-release | $0.22, 340,203 tokens, 307 s, 2 builds, 0 failed | $0.27, 344,778 tokens, 269 s, 3 builds, 1 failed |
| 4-offline | $0.33, 353,446 tokens, 344 s, 2 builds, 0 failed | $0.38, 418,171 tokens, 355 s, 2 builds, 0 failed |

Failed runs:

- jeka run 2, step 4-offline: free: the cities are shown at start, in order

Runs to check by hand: a shell command names an outside URL, on a host that builds need:

- jeka run 1: `cd /work; ls -la /dev/kvm; nproc; free -g|head -2; cat ~/.jeka/global.properties; ls -R /opt/jeka-android-plugin | head -30; jeka -cp=dev.jeka:android-plugin:0.12.5-0 android: --doc | head -120; jeka -cp=dev.jeka:kotlin-plugin kotlin: --doc | head -60`
- jeka run 2: `cd /work; jeka -cp=dev.jeka:android-plugin:0.12.5-0 android: --doc; jeka -cp=dev.jeka:kotlin-plugin kotlin: --doc 2>&1 | tail -50; ls -l /dev/kvm; ls -A; which curl python3 unzip; for p in com/google/android/material/material androidx/recyclerview/recyclerview;do curl -s https://dl.google.com/dl/and`
- jeka run 3: `cd /work; mkdir -p src/main/kotlin/com/example/weather src/main/res/{layout,values,xml,drawable} src/test/kotlin/com/example/weather`
- jeka run 4: `cd /tmp; jeka -cp=dev.jeka:android-plugin:0.12.5-0 android: --doc | head -150; jeka -cp=dev.jeka:kotlin-plugin kotlin: --doc; ls -l /dev/kvm; nproc; free -g|head -2`
- jeka run 5: `cd /work; ls -la /dev/kvm; nproc; free -g | head -2; ls ~/.jeka ~/.jeka/cache; which python3 node`
- gradle run 1: `pwd; ls -la; S=/opt/android-sdk; ls $S $S/platforms $S/build-tools $S/system-images/* $S/system-images/*/*; which gradle java adb emulator python3; java -version 2>&1; gradle --version; ls ~/.gradle ~/.android ~/.m2; env | grep -i -E 'proxy|android|java|gradle'; ls -l /dev/kvm; nproc; free -g; df -h`
- gradle run 2: `ls -la /work ~ ; S=/opt/android-sdk; ls $S $S/platforms $S/build-tools $S/system-images/*/* ; ls $S/licenses; java -version 2>&1; which gradle java; gradle --version; ls -l /dev/kvm; nproc; free -g; env | grep -i -E 'android|java|gradle|proxy'; ls ~/.gradle ~/.android; $S/emulator/emulator -list-avd`
- gradle run 3: `pwd; ls -la; S=/opt/android-sdk; ls $S $S/platforms $S/build-tools $S/system-images/*/* $S/licenses; java -version 2>&1; which gradle java python3 adb emulator; gradle --version 2>&1|head -20; env|grep -i -E 'android|java|proxy|gradle'; ls ~/.gradle ~/.m2 ~/.android; ls -l /dev/kvm; nproc; free -g|h`
- gradle run 4: `ls -la /work; S=/opt/android-sdk; ls $S $S/platforms $S/build-tools $S/system-images/*/* $S/cmdline-tools 2>&1; ls -la $S | head -5; java -version 2>&1; which gradle python3 node; gradle --version 2>&1|head -20; ls -la /dev/kvm; id; nproc; free -g|head -2; env | grep -i -E 'proxy|android|java|gradle`
- gradle run 5: `ls -la /work; S=/opt/android-sdk; ls $S $S/platforms $S/build-tools $S/system-images/*/* $S/licenses; which java gradle adb kotlinc; java -version 2>&1; gradle --version 2>&1|head -20; ls -la ~/.gradle ~/.m2 ~/.android 2>&1; ls -l /dev/kvm; nproc; free -g|head -2; env|grep -i -E "proxy|android|java|`
