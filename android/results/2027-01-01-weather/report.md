# Campaign 2027-01-01-weather

- Model: `claude-opus-5-6`, effort `medium`; Claude Code 2.1.355
- Tools: JeKa 0.12.5 (built from commit 13ee9959), Gradle 9.9.4; Java 21
- Runs from 2027-01-01T20:27:24+00:00 to 2027-01-01T20:29:12+00:00
- Limit per run: 90 min, 20,000,000 tokens

One run is one session: 1-create, then 2-editions, then 3-release, then 4-offline. 
Median (min – max) over the **successful** runs. A run succeeds when, after every step, the agent's tests pass and the external acceptance test passes, within the limit. Read the success rate first: a tool with failed runs is measured on its easiest ones.

## Web closed

| | JeKa | Gradle |
|---|---:|---:|
| Successful runs | 5 / 5 | 0 / 0 |
| Stopped by the limit | 0 | 0 |
| Total tokens | 1,204,843 (1,137,069 – 1,666,678) | n/a |
| Input tokens, not cached | 50 (48 – 62) | n/a |
| Cache write tokens | 64,881 (61,421 – 71,309) | n/a |
| Cache read tokens | 1,107,543 (1,036,695 – 1,560,098) | n/a |
| Output tokens, thinking included | 34,604 (33,725 – 35,584) | n/a |
| Thinking tokens | 6,395 (5,357 – 6,970) | n/a |
| Time, end to end (s) | 946 (864 – 984) | n/a |
| of which build commands (s) | 504 (385 – 515) | n/a |
| of which downloading (s) | 81 (66 – 103) | n/a |
| Cost at API prices (USD) | 1.43 (1.40 – 1.59) | n/a |
| Turns | 26 (23 – 32) | n/a |
| Tool calls | 19 (18 – 25) | n/a |
| Builds | 9 (6 – 11) | n/a |
| Failed builds | 0 (0 – 1) | n/a |
| Read from build output (tokens, estimate) | 6,176 (5,018 – 9,888) | n/a |
| Read from tool help (tokens, estimate) | 2,836 (544 – 9,015) | n/a |
| Read from the web (tokens, estimate) | 103 (0 – 472) | n/a |

Cumulated after each step: does the learning cost of a tool pay off along the way?

| After step | JeKa | Gradle |
|---|---:|---:|
| 1-create | $0.64, 329,764 tokens, 274 s | n/a |
| 2-editions | $0.89, 575,457 tokens, 396 s | n/a |
| 3-release | $1.10, 869,951 tokens, 596 s | n/a |
| 4-offline | $1.43, 1,204,843 tokens, 946 s | n/a |

Each step alone:

| Step | JeKa | Gradle |
|---|---:|---:|
| 1-create | $0.64, 329,764 tokens, 274 s, 3 builds, 0 failed | n/a |
| 2-editions | $0.23, 234,527 tokens, 130 s, 2 builds, 0 failed | n/a |
| 3-release | $0.21, 288,795 tokens, 203 s, 2 builds, 0 failed | n/a |
| 4-offline | $0.35, 334,892 tokens, 330 s, 2 builds, 0 failed | n/a |

Runs to check by hand: a shell command names an outside URL, on a host that builds need:

- jeka run 1: `cd /tmp; mkdir -p docs && cd docs; jeka -cp="dev.jeka:android-plugin:0.12.5-0" android: --doc; jeka -cp=dev.jeka:kotlin-plugin kotlin: --doc | head -80`
- jeka run 2: `cd /work; jeka -cp=dev.jeka:android-plugin:0.12.5-0 android: --doc | head -150; echo =====; jeka -cp=dev.jeka:kotlin-plugin kotlin: --doc | head -80`
- jeka run 3: `for a in com/squareup/okhttp3/okhttp org/jetbrains/kotlinx/kotlinx-serialization-json org/jetbrains/kotlinx/kotlinx-coroutines-android org/jetbrains/kotlin/kotlin-serialization-compiler-plugin; do echo "$a"; curl -s https://repo1.maven.org/maven2/$a/maven-metadata.xml | grep '<version>' | tail -6|tr`
- jeka run 4: `cd /tmp; ls -l /dev/kvm; nproc; free -g|head -2; mkdir -p d; cd d; jeka -cp=dev.jeka:android-plugin:0.12.5-0 android: --doc; jeka -cp=dev.jeka:kotlin-plugin kotlin: --doc`
- jeka run 5: `cd /tmp; ls -l /dev/kvm; nproc; free -g|head -2; df -h /work|tail -1; ls ~/.m2 ~/.jeka ~/.jeka/cache 2>&1; which curl adb kotlinc python3`
