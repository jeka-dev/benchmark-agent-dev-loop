# Campaign bookmarks-opus-5.6-medium

- Model: `claude-opus-5-6`, effort `medium`; Claude Code 2.1.355
- Tools: JeKa 0.12.5 (built from commit d4633a1a), Gradle 9.9.4; Java 21
- Runs from 2026-12-30T00:12:22+00:00 to 2026-12-30T02:03:56+00:00
- Limit per run: 90 min, 20,000,000 tokens

One run is one session: 1-create, then 2-search, then 3-links, then 4-reports. 
Median (min – max) over the **successful** runs. A run succeeds when, after every step, the agent's tests pass and the external acceptance test passes, within the limit. Read the success rate first: a tool with failed runs is measured on its easiest ones.

## Web closed

| | JeKa | Gradle |
|---|---:|---:|
| Successful runs | 5 / 5 | 5 / 5 |
| Stopped by the limit | 0 | 0 |
| Total tokens | 1,850,912 (1,340,752 – 2,226,497) | 2,184,581 (1,669,494 – 4,020,295) |
| Input tokens, not cached | 64 (50 – 70) | 70 (60 – 98) |
| Cache write tokens | 92,956 (85,219 – 112,227) | 104,676 (91,409 – 141,172) |
| Cache read tokens | 1,698,383 (1,193,216 – 2,058,065) | 2,019,570 (1,526,318 – 3,800,038) |
| Output tokens, thinking included | 56,141 (52,498 – 59,869) | 63,585 (51,707 – 78,987) |
| Thinking tokens | 17,597 (14,896 – 20,485) | 17,874 (14,448 – 23,908) |
| Time, end to end (s) | 1,805 (1,662 – 1,887) | 1,552 (1,486 – 2,480) |
| of which build commands (s) | 1,183 (760 – 1,197) | 751 (672 – 1,122) |
| of which downloading (s) | 107 (105 – 120) | 53 (36 – 56) |
| Cost at API prices (USD) | 2.28 (2.03 – 2.43) | 2.45 (2.07 – 3.47) |
| Turns | 36 (31 – 40) | 41 (34 – 65) |
| Tool calls | 28 (21 – 30) | 31 (26 – 52) |
| Builds | 12 (12 – 14) | 13 (7 – 20) |
| Failed builds | 0 (0 – 2) | 2 (0 – 4) |
| Read from build output (tokens, estimate) | 10,183 (8,102 – 15,920) | 4,157 (3,165 – 8,591) |
| Read from tool help (tokens, estimate) | 0 (0 – 859) | 1,305 (716 – 1,734) |
| Read from the web (tokens, estimate) | 0 (0 – 0) | 790 (0 – 1,553) |

Cumulated after each step: does the learning cost of a tool pay off along the way?

| After step | JeKa | Gradle |
|---|---:|---:|
| 1-create | $0.66, 296,773 tokens, 422 s | $0.90, 449,579 tokens, 560 s |
| 2-search | $1.14, 667,223 tokens, 789 s | $1.35, 947,670 tokens, 826 s |
| 3-links | $1.45, 972,250 tokens, 1,046 s | $1.72, 1,222,192 tokens, 1,074 s |
| 4-reports | $2.28, 1,850,912 tokens, 1,805 s | $2.45, 2,184,581 tokens, 1,552 s |

Each step alone:

| Step | JeKa | Gradle |
|---|---:|---:|
| 1-create | $0.66, 296,773 tokens, 422 s, 4 builds, 0 failed | $0.90, 449,579 tokens, 560 s, 5 builds, 1 failed |
| 2-search | $0.48, 370,450 tokens, 301 s, 3 builds, 0 failed | $0.43, 407,174 tokens, 296 s, 3 builds, 0 failed |
| 3-links | $0.32, 305,027 tokens, 256 s, 2 builds, 0 failed | $0.36, 354,849 tokens, 248 s, 3 builds, 0 failed |
| 4-reports | $0.74, 818,337 tokens, 662 s, 3 builds, 0 failed | $0.73, 703,327 tokens, 449 s, 2 builds, 1 failed |

Runs to check by hand: a shell command names an outside URL, on a host that builds need:

- jeka run 1: `cd /work`
- jeka run 2: `cd /work`
- jeka run 3: `cd /work`
- jeka run 4: `cd /work`
- jeka run 5: `cd /work`
- gradle run 1: `ls -la /work ~ ~/.gradle ~/.android 2>&1; ls /opt/android-sdk /opt/android-sdk/{platforms,build-tools,system-images/*/*}; java -version 2>&1; which gradle kotlinc adb; gradle --version; env | grep -i -E 'android|java|gradle|proxy'; ls -l /dev/kvm; id; nproc; free -g; df -h /work; curl -s https://dl.`
- gradle run 2: `cd /tmp; curl -sm 20 https://dl.google.com/dl/android/maven2/com/android/application/com.android.application.gradle.plugin/maven-metadata.xml | grep -E '>(8\.1[1-9]|9)\.[0-9.]+<|release'; curl -sm 20 https://dl.google.com/dl/android/maven2/androidx/compose/compose-bom/maven-metadata.xml | tail -15; `
- gradle run 3: `ls -la /work ~ ; S=/opt/android-sdk; ls $S $S/platforms $S/build-tools $S/system-images/*/* ; cat $S/system-images/*/*/*/source.properties; ls -ld $S; java -version 2>&1; which gradle; gradle --version; ls ~/.gradle ~/.m2 ~/.android; $S/emulator/emulator -list-avds; ls -l /dev/kvm; id; nproc; free -`
- gradle run 4: `ls -la /work /opt/android-sdk /opt/android-sdk/{platforms,build-tools,system-images/*/*,licenses}; java -version 2>&1; which gradle java; ls ~/.gradle ~/.android /opt; ls -l /dev/kvm; id; nproc; free -g; env | grep -i -E 'android|java|gradle|proxy'; ls -a ~/.gradle/wrapper/dists; for u in https://dl`
- gradle run 5: `cd /work; ls -la; S=/opt/android-sdk; ls $S $S/platforms $S/build-tools $S/system-images/*/* $S/cmdline-tools; java -version 2>&1; which gradle && gradle --version; ls ~/.gradle ~/.m2 2>&1; ls -la /dev/kvm; id; env | grep -i -E 'android|proxy|java|gradle'; nproc; free -g|head -2; $S/emulator/emulato`
