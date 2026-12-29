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
| Successful runs | 0 / 5 | 0 / 5 |
| Stopped by the limit | 0 | 0 |
| Total tokens | n/a | n/a |
| Input tokens, not cached | n/a | n/a |
| Cache write tokens | n/a | n/a |
| Cache read tokens | n/a | n/a |
| Output tokens, thinking included | n/a | n/a |
| Thinking tokens | n/a | n/a |
| Time, end to end (s) | n/a | n/a |
| of which build commands (s) | n/a | n/a |
| of which downloading (s) | n/a | n/a |
| Cost at API prices (USD) | n/a | n/a |
| Turns | n/a | n/a |
| Tool calls | n/a | n/a |
| Builds | n/a | n/a |
| Failed builds | n/a | n/a |
| Read from build output (tokens, estimate) | n/a | n/a |
| Read from tool help (tokens, estimate) | n/a | n/a |
| Read from the web (tokens, estimate) | n/a | n/a |

Cumulated after each step: does the learning cost of a tool pay off along the way?

| After step | JeKa | Gradle |
|---|---:|---:|
| 1-create | n/a | n/a |
| 2-editions | n/a | n/a |
| 3-release | n/a | n/a |
| 4-offline | n/a | n/a |

Each step alone:

| Step | JeKa | Gradle |
|---|---:|---:|
| 1-create | n/a | n/a |
| 2-editions | n/a | n/a |
| 3-release | n/a | n/a |
| 4-offline | n/a | n/a |

Failed runs:

- jeka run 1, step 4-offline: free-release: identity of the APK, paid-release: identity of the APK
- jeka run 2, step 4-offline: free-release: identity of the APK, paid-release: identity of the APK
- jeka run 3, step 4-offline: free-release: identity of the APK, paid-release: identity of the APK, free: the cities are shown at start, in order
- jeka run 4, step 1-create: weather: the cities are shown at start, in order
- jeka run 5, step 4-offline: free-release: identity of the APK, paid-release: identity of the APK
- gradle run 1, step 2-editions: free: the cities are shown at start, in order
- gradle run 2, step 4-offline: free-release: identity of the APK, paid-release: identity of the APK
- gradle run 3, step 4-offline: free-release: identity of the APK, paid-release: identity of the APK
- gradle run 4, step 4-offline: free-release: identity of the APK, paid-release: identity of the APK
- gradle run 5, step 4-offline: free-release: identity of the APK, paid-release: identity of the APK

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
