# Campaign master-c512ab82-8steps

- Model: `claude-opus-5-6`, effort `high`; Claude Code 2.1.355
- Tools: JeKa 0.12.4 (built from commit c512ab82), Maven 3.9.16, Gradle 9.9.4; Java 21
- Runs from 2026-12-24T02:29:00+00:00 to 2026-12-24T02:29:52+00:00
- Limit per run: 45 min, 8,000,000 tokens

One run is one session: 1-create, then 2-csv, then 3-rules, then 4-mapstruct, then 5-concurrency, then 6-custom-build, then 7-codegen, then 8-signature. 
Median (min – max) over the **successful** runs. A run succeeds when, after every step, the agent's tests pass and the external acceptance test passes, within the limit. Read the success rate first: a tool with failed runs is measured on its easiest ones.

## Web closed

| | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| Successful runs | 3 / 3 | 0 / 0 | 0 / 0 |
| Stopped by the limit | 0 | 0 | 0 |
| Total tokens | 3,280,522 (2,711,344 – 3,661,548) | n/a | n/a |
| Input tokens, not cached | 84 (76 – 86) | n/a | n/a |
| Cache write tokens | 140,053 (129,641 – 154,059) | n/a | n/a |
| Cache read tokens | 3,072,362 (2,517,414 – 3,436,445) | n/a | n/a |
| Output tokens, thinking included | 68,023 (64,213 – 70,958) | n/a | n/a |
| Thinking tokens | 15,998 (15,334 – 16,147) | n/a | n/a |
| Time, end to end (s) | 849 (816 – 874) | n/a | n/a |
| of which build commands (s) | 319 (290 – 369) | n/a | n/a |
| of which downloading (s) | 34 (33 – 37) | n/a | n/a |
| Cost at API prices (USD) | 3.10 (2.83 – 3.34) | n/a | n/a |
| Turns | 42 (35 – 42) | n/a | n/a |
| Tool calls | 34 (27 – 34) | n/a | n/a |
| Builds | 16 (15 – 17) | n/a | n/a |
| Failed builds | 1 (0 – 1) | n/a | n/a |
| Read from build output (tokens, estimate) | 18,878 (18,875 – 20,396) | n/a | n/a |
| Read from tool help (tokens, estimate) | 1,712 (1,208 – 2,752) | n/a | n/a |
| Read from the web (tokens, estimate) | 5,664 (2,058 – 10,217) | n/a | n/a |

Cumulated after each step: does the learning cost of a tool pay off along the way?

| After step | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| 1-create | $0.57, 281,861 tokens, 110 s | n/a | n/a |
| 2-csv | $0.95, 564,991 tokens, 204 s | n/a | n/a |
| 3-rules | $1.31, 820,229 tokens, 295 s | n/a | n/a |
| 4-mapstruct | $1.59, 1,201,119 tokens, 354 s | n/a | n/a |
| 5-concurrency | $1.84, 1,523,389 tokens, 522 s | n/a | n/a |
| 6-custom-build | $2.23, 2,130,302 tokens, 597 s | n/a | n/a |
| 7-codegen | $2.66, 2,669,657 tokens, 722 s | n/a | n/a |
| 8-signature | $3.10, 3,280,522 tokens, 849 s | n/a | n/a |

Each step alone:

| Step | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| 1-create | $0.57, 281,861 tokens, 110 s, 4 builds, 0 failed | n/a | n/a |
| 2-csv | $0.38, 274,027 tokens, 96 s, 2 builds, 0 failed | n/a | n/a |
| 3-rules | $0.37, 255,238 tokens, 91 s, 1 builds, 0 failed | n/a | n/a |
| 4-mapstruct | $0.19, 279,140 tokens, 49 s, 1 builds, 0 failed | n/a | n/a |
| 5-concurrency | $0.25, 309,298 tokens, 152 s, 1 builds, 0 failed | n/a | n/a |
| 6-custom-build | $0.39, 581,798 tokens, 75 s, 3 builds, 0 failed | n/a | n/a |
| 7-codegen | $0.52, 722,105 tokens, 125 s, 2 builds, 0 failed | n/a | n/a |
| 8-signature | $0.43, 610,865 tokens, 102 s, 2 builds, 0 failed | n/a | n/a |

Runs to check by hand: a shell command names an outside URL, on a host that builds need:

- jeka run 1: `cd /work; ls -la; java -version 2>&1; which jeka mvn gradle; ls ~/.jeka ~/.m2 2>&1 | head; env | grep -i -E 'jeka|java|proxy'; curl -s -m 20 https://repo1.maven.org/maven2/dev/jeka/jeka-core/maven-metadata.xml | tail -25; curl -s -m 20 https://repo1.maven.org/maven2/dev/jeka/springboot-plugin/maven-`
- jeka run 2: `ls -la /work; which java jeka mvn gradle; java -version 2>&1; ls -la ~ ~/.jeka ~/.m2 2>&1 | head -50; env | grep -i -E 'java|jeka|proxy|maven'; curl -sI https://repo.maven.apache.org/maven2/ | head -3; curl -s https://repo.maven.apache.org/maven2/dev/jeka/jeka-core/maven-metadata.xml | tail -15; cur`
- jeka run 3: `cd /work; ls -la; which java jeka mvn curl git; java -version 2>&1; echo $JAVA_HOME; ls -la ~/.jeka ~/.m2 2>&1 | head -30; env | grep -i -E 'proxy|jeka|maven'; curl -s -m 20 https://repo.maven.apache.org/maven2/dev/jeka/jeka-core/maven-metadata.xml | tail -30; curl -s -m 20 https://repo.maven.apache`
