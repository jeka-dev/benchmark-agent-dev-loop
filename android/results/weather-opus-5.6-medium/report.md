# Campaign weather-opus-5.6-medium

- Model: `claude-opus-5-6`, effort `medium`; Claude Code 2.1.355
- Tools: JeKa 0.12.5 (built from commit 89bf032b), Gradle 9.9.4; Java 21
- Runs from 2026-12-29T12:01:45+00:00 to 2026-12-29T13:30:36+00:00
- Limit per run: 90 min, 20,000,000 tokens

One run is one session: 1-create, then 2-editions, then 3-release, then 4-offline. 
Median (min – max) over the **successful** runs. A run succeeds when, after every step, the agent's tests pass and the external acceptance test passes, within the limit. Read the success rate first: a tool with failed runs is measured on its easiest ones.

## Web closed

| | JeKa | Gradle |
|---|---:|---:|
| Successful runs | 3 / 5 | 4 / 5 |
| Stopped by the limit | 0 | 0 |
| Total tokens | 2,419,508 (2,146,203 – 2,521,142) | 1,544,029 (1,223,902 – 1,707,430) |
| Input tokens, not cached | 74 (70 – 84) | 57 (50 – 68) |
| Cache write tokens | 88,677 (87,849 – 98,253) | 70,488 (58,328 – 72,884) |
| Cache read tokens | 2,271,772 (2,015,309 – 2,387,334) | 1,433,434 (1,126,993 – 1,593,766) |
| Output tokens, thinking included | 45,047 (42,975 – 49,409) | 39,760 (37,480 – 42,344) |
| Thinking tokens | 7,158 (6,348 – 8,079) | 7,701 (7,121 – 8,090) |
| Time, end to end (s) | 2,054 (1,551 – 2,488) | 1,204 (1,005 – 1,398) |
| of which build commands (s) | 758 (667 – 1,124) | 519 (495 – 710) |
| of which downloading (s) | 109 (94 – 114) | 48 (38 – 54) |
| Cost at API prices (USD) | 2.09 (1.97 – 2.23) | 1.64 (1.46 – 1.74) |
| Turns | 39 (34 – 46) | 36 (27 – 42) |
| Tool calls | 32 (28 – 39) | 28 (23 – 38) |
| Builds | 13 (12 – 14) | 10 (7 – 11) |
| Failed builds | 1 (1 – 4) | 2 (1 – 2) |
| Read from build output (tokens, estimate) | 11,227 (6,662 – 13,976) | 4,578 (3,822 – 6,220) |
| Read from tool help (tokens, estimate) | 7,348 (1,063 – 7,424) | 1,160 (754 – 1,297) |
| Read from the web (tokens, estimate) | 0 (0 – 0) | 339 (248 – 2,894) |

Cumulated after each step: does the learning cost of a tool pay off along the way?

| After step | JeKa | Gradle |
|---|---:|---:|
| 1-create | $0.64, 289,954 tokens, 345 s | $0.65, 380,564 tokens, 376 s |
| 2-editions | $1.11, 1,048,304 tokens, 1,009 s | $0.92, 594,591 tokens, 556 s |
| 3-release | $1.67, 1,847,843 tokens, 1,502 s | $1.24, 1,055,459 tokens, 851 s |
| 4-offline | $2.09, 2,419,508 tokens, 2,054 s | $1.64, 1,544,029 tokens, 1,204 s |

Each step alone:

| Step | JeKa | Gradle |
|---|---:|---:|
| 1-create | $0.64, 289,954 tokens, 345 s, 3 builds, 1 failed | $0.65, 380,564 tokens, 376 s, 4 builds, 2 failed |
| 2-editions | $0.65, 751,628 tokens, 625 s, 2 builds, 0 failed | $0.28, 229,559 tokens, 169 s, 2 builds, 0 failed |
| 3-release | $0.49, 771,551 tokens, 502 s, 6 builds, 1 failed | $0.25, 403,868 tokens, 250 s, 3 builds, 0 failed |
| 4-offline | $0.41, 511,719 tokens, 552 s, 2 builds, 0 failed | $0.40, 483,376 tokens, 353 s, 2 builds, 0 failed |

Failed runs:

- jeka run 3, step 4-offline: free: the cities are shown at start, in order
- jeka run 4, step 1-create: weather: the cities are shown at start, in order
- gradle run 1, step 2-editions: free: the cities are shown at start, in order

Runs to check by hand: a shell command names an outside URL, on a host that builds need:

- jeka run 1: `cd /work; ls -la /dev/kvm; nproc; free -g|head -2`
- jeka run 2: `cd /work; ls -la /dev/kvm; nproc; free -g | head -2; ls -a; jeka -cp=dev.jeka:android-plugin:0.12.5-0 android: --doc | cut -c1-220`
- jeka run 3: `cd /work; mkdir -p src/main/{kotlin/com/example/weather,res/{values,layout,xml,drawable,mipmap-anydpi}} src/test/kotlin/com/example/weather dist`
- jeka run 4: `cd /work; ls -la /dev/kvm; free -g|head -2; nproc; cat ~/.jeka/global.properties; jeka -cp=dev.jeka:kotlin-plugin kotlin: --doc | head -80; jeka -cp=dev.jeka:android-plugin:0.12.5-0 android: --doc | cut -c1-220`
- jeka run 5: `cd /work; mkdir -p src/main/{kotlin/com/example/weather,res/{layout,values,xml,drawable}} src/test/kotlin/com/example/weather`
- gradle run 1: `for u in https://dl.google.com/dl/android/maven2/com/android/tools/build/gradle/maven-metadata.xml https://repo.maven.apache.org/maven2/com/squareup/okhttp3/okhttp/maven-metadata.xml https://repo.maven.apache.org/maven2/org/jetbrains/kotlin/kotlin-gradle-plugin/maven-metadata.xml https://repo.maven.`
- gradle run 2: `ls -la /work; java -version 2>&1; which gradle kotlin adb python3; gradle --version 2>&1|head -20; S=/opt/android-sdk; ls $S $S/platforms $S/build-tools $S/system-images/*/* ; ls -la $S; ls ~/.gradle ~/.m2 ~/.android 2>&1; ls -l /dev/kvm; nproc; free -g; id; env|grep -i -E 'proxy|android|java|gradle`
- gradle run 3: `ls -la /work ~ ; S=/opt/android-sdk; ls $S $S/platforms $S/build-tools $S/system-images/*/* $S/licenses; java -version 2>&1; which gradle adb; gradle --version; ls ~/.gradle ~/.m2 ~/.android; $S/emulator/emulator -list-avds; ls -l /dev/kvm; nproc; free -g; env | grep -i -E 'proxy|android|java|gradle`
- gradle run 4: `for u in https://dl.google.com/dl/android/maven2/com/android/application/com.android.application.gradle.plugin/maven-metadata.xml https://repo1.maven.org/maven2/org/jetbrains/kotlin/kotlin-gradle-plugin/maven-metadata.xml https://repo1.maven.org/maven2/com/squareup/okhttp3/okhttp/maven-metadata.xml `
- gradle run 5: `ls -la /work; S=/opt/android-sdk; ls $S $S/*/ ; ls $S/system-images/*/*; java -version 2>&1; which gradle java adb kvm; gradle --version; ls -la /dev/kvm; ls ~/.gradle ~/.m2 ~/.android; env | grep -i -E 'proxy|java|gradle|android'; nproc; free -g; ls -ld $S; id; for u in https://dl.google.com/dl/and`
