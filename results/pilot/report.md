# Campaign pilot

- Model: `claude-opus-5-6`, effort `high`; Claude Code 2.1.355
- Tools: JeKa 0.12.0, Maven 3.9.16, Gradle 9.9.4; Java 21
- Runs from 2026-12-22T08:21:44+00:00 to 2026-12-22T08:30:01+00:00
- Limit per run: 45 min, 8,000,000 tokens

Median (min – max) over the **successful** runs. A run succeeds when the agent's tests pass and the external acceptance test passes, within the limit. Read the success rate first: a tool with failed runs is measured on its easiest ones.

## Web closed

| | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| Successful runs | 1 / 1 | 1 / 1 | 1 / 1 |
| Stopped by the limit | 0 | 0 | 0 |
| Total tokens | 394,721 (394,721 – 394,721) | 126,039 (126,039 – 126,039) | 123,030 (123,030 – 123,030) |
| Input tokens, not cached | 18 (18 – 18) | 8 (8 – 8) | 8 (8 – 8) |
| Cache write tokens | 43,835 (43,835 – 43,835) | 16,100 (16,100 – 16,100) | 15,328 (15,328 – 15,328) |
| Cache read tokens | 336,930 (336,930 – 336,930) | 97,587 (97,587 – 97,587) | 96,536 (96,536 – 96,536) |
| Output tokens, thinking included | 13,938 (13,938 – 13,938) | 12,344 (12,344 – 12,344) | 11,158 (11,158 – 11,158) |
| Thinking tokens | 1,453 (1,453 – 1,453) | 1,332 (1,332 – 1,332) | 1,252 (1,252 – 1,252) |
| Time, end to end (s) | 172 (172 – 172) | 116 (116 – 116) | 130 (130 – 130) |
| of which build commands (s) | 63 (63 – 63) | 25 (25 – 25) | 45 (45 – 45) |
| of which downloading (s) | 25 (25 – 25) | 16 (16 – 16) | 22 (22 – 22) |
| Cost at API prices (USD) | 0.70 (0.70 – 0.70) | 0.40 (0.40 – 0.40) | 0.37 (0.37 – 0.37) |
| Turns | 12 (12 – 12) | 4 (4 – 4) | 4 (4 – 4) |
| Tool calls | 11 (11 – 11) | 3 (3 – 3) | 3 (3 – 3) |
| Builds | 4 (4 – 4) | 2 (2 – 2) | 1 (1 – 1) |
| Failed builds | 1 (1 – 1) | 0 (0 – 0) | 0 (0 – 0) |
| Read from build output (tokens, estimate) | 5,384 (5,384 – 5,384) | 656 (656 – 656) | 414 (414 – 414) |
| Read from tool help (tokens, estimate) | 4,538 (4,538 – 4,538) | 0 (0 – 0) | 424 (424 – 424) |
| Read from the web (tokens, estimate) | 2,978 (2,978 – 2,978) | 0 (0 – 0) | 0 (0 – 0) |

Runs to check by hand: a shell command names an outside URL, on a host that builds need:

- jeka run 1: `cd /work; ls -la; which java jeka mvn gradle curl; java -version 2>&1; ls -la ~/.jeka ~/.m2 ~/.sdkman 2>&1 | head -30; env | grep -i -E 'jeka|java|proxy'; curl -sI https://repo1.maven.org/maven2/ | head -3; curl -s https://repo1.maven.org/maven2/dev/jeka/jeka-core/maven-metadata.xml; curl -s https:/`
- maven run 1: `cd /work; ls -la; java -version 2>&1; mvn -version 2>&1; ls ~/.m2 ~/.m2/repository/org/springframework/boot/spring-boot-starter-parent 2>&1; cat ~/.m2/settings.xml; curl -s -m 20 https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot-starter-parent/maven-metadata.xml | grep -E '<r`
- gradle run 1: `cd /work; ls -la; java -version 2>&1; gradle --version 2>&1 | head -20; ls ~/.gradle ~/.m2 2>&1; env | grep -i -E 'proxy|gradle|java'; curl -sS -m 15 https://repo1.maven.org/maven2/org/springframework/boot/spring-boot/maven-metadata.xml | grep -E '<(release|latest|version)>' | tail -12; curl -sS -m `

## Web open

| | JeKa | Maven | Gradle |
|---|---:|---:|---:|
| Successful runs | 1 / 1 | 1 / 1 | 1 / 1 |
| Stopped by the limit | 0 | 0 | 0 |
| Total tokens | 311,600 (311,600 – 311,600) | 149,885 (149,885 – 149,885) | 126,797 (126,797 – 126,797) |
| Input tokens, not cached | 16 (16 – 16) | 10 (10 – 10) | 8 (8 – 8) |
| Cache write tokens | 33,548 (33,548 – 33,548) | 17,304 (17,304 – 17,304) | 16,397 (16,397 – 16,397) |
| Cache read tokens | 264,890 (264,890 – 264,890) | 121,192 (121,192 – 121,192) | 98,813 (98,813 – 98,813) |
| Output tokens, thinking included | 13,146 (13,146 – 13,146) | 11,379 (11,379 – 11,379) | 11,579 (11,579 – 11,579) |
| Thinking tokens | 1,398 (1,398 – 1,398) | 1,045 (1,045 – 1,045) | 1,177 (1,177 – 1,177) |
| Time, end to end (s) | 142 (142 – 142) | 107 (107 – 107) | 135 (135 – 135) |
| of which build commands (s) | 33 (33 – 33) | 22 (22 – 22) | 48 (48 – 48) |
| of which downloading (s) | 17 (17 – 17) | 17 (17 – 17) | 24 (24 – 24) |
| Cost at API prices (USD) | 0.58 (0.58 – 0.58) | 0.39 (0.39 – 0.39) | 0.38 (0.38 – 0.38) |
| Turns | 10 (10 – 10) | 5 (5 – 5) | 4 (4 – 4) |
| Tool calls | 9 (9 – 9) | 4 (4 – 4) | 3 (3 – 3) |
| Builds | 3 (3 – 3) | 2 (2 – 2) | 1 (1 – 1) |
| Failed builds | 1 (1 – 1) | 0 (0 – 0) | 0 (0 – 0) |
| Read from build output (tokens, estimate) | 3,683 (3,683 – 3,683) | 1,662 (1,662 – 1,662) | 376 (376 – 376) |
| Read from tool help (tokens, estimate) | 1,240 (1,240 – 1,240) | 0 (0 – 0) | 917 (917 – 917) |
| Read from the web (tokens, estimate) | 2,319 (2,319 – 2,319) | 202 (202 – 202) | 0 (0 – 0) |
