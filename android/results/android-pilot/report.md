# Campaign android-pilot

- Model: `claude-opus-5-6`, effort `medium`; Claude Code 2.1.355
- Tools: JeKa 0.12.6 (built from commit 3fe10022), Gradle 9.9.4; Java 21
- Runs from 2026-12-28T11:16:10+00:00 to 2026-12-28T11:19:31+00:00
- Limit per run: 90 min, 20,000,000 tokens

One run is one session: 1-create, then 2-pin, then 3-sort, then 4-draft. 
Median (min – max) over the **successful** runs. A run succeeds when, after every step, the agent's tests pass and the external acceptance test passes, within the limit. Read the success rate first: a tool with failed runs is measured on its easiest ones.

## Web closed

| | JeKa | Gradle |
|---|---:|---:|
| Successful runs | 1 / 1 | 1 / 1 |
| Stopped by the limit | 0 | 0 |
| Total tokens | 3,474,403 (3,474,403 – 3,474,403) | 2,297,828 (2,297,828 – 2,297,828) |
| Input tokens, not cached | 90 (90 – 90) | 72 (72 – 72) |
| Cache write tokens | 124,410 (124,410 – 124,410) | 95,268 (95,268 – 95,268) |
| Cache read tokens | 3,299,336 (3,299,336 – 3,299,336) | 2,148,330 (2,148,330 – 2,148,330) |
| Output tokens, thinking included | 50,567 (50,567 – 50,567) | 54,158 (54,158 – 54,158) |
| Thinking tokens | 11,348 (11,348 – 11,348) | 9,874 (9,874 – 9,874) |
| Time, end to end (s) | 1,666 (1,666 – 1,666) | 1,388 (1,388 – 1,388) |
| of which build commands (s) | 635 (635 – 635) | 759 (759 – 759) |
| of which downloading (s) | 220 (220 – 220) | 61 (61 – 61) |
| Cost at API prices (USD) | 2.67 (2.67 – 2.67) | 2.28 (2.28 – 2.28) |
| Turns | 58 (58 – 58) | 45 (45 – 45) |
| Tool calls | 49 (49 – 49) | 37 (37 – 37) |
| Builds | 11 (11 – 11) | 15 (15 – 15) |
| Failed builds | 3 (3 – 3) | 3 (3 – 3) |
| Read from build output (tokens, estimate) | 11,135 (11,135 – 11,135) | 5,245 (5,245 – 5,245) |
| Read from tool help (tokens, estimate) | 9,256 (9,256 – 9,256) | 1,329 (1,329 – 1,329) |
| Read from the web (tokens, estimate) | 3,470 (3,470 – 3,470) | 0 (0 – 0) |

Cumulated after each step: does the learning cost of a tool pay off along the way?

| After step | JeKa | Gradle |
|---|---:|---:|
| 1-create | $1.04, 932,503 tokens, 502 s | $1.12, 829,792 tokens, 618 s |
| 2-pin | $1.56, 1,691,944 tokens, 779 s | $1.50, 1,237,384 tokens, 828 s |
| 3-sort | $2.04, 2,268,681 tokens, 1,011 s | $1.96, 1,735,740 tokens, 1,100 s |
| 4-draft | $2.67, 3,474,403 tokens, 1,666 s | $2.28, 2,297,828 tokens, 1,388 s |

Each step alone:

| Step | JeKa | Gradle |
|---|---:|---:|
| 1-create | $1.04, 932,503 tokens, 502 s, 6 builds, 1 failed | $1.12, 829,792 tokens, 618 s, 6 builds, 2 failed |
| 2-pin | $0.52, 759,441 tokens, 277 s, 3 builds, 2 failed | $0.38, 407,592 tokens, 210 s, 3 builds, 0 failed |
| 3-sort | $0.48, 576,737 tokens, 232 s, 1 builds, 0 failed | $0.46, 498,356 tokens, 272 s, 3 builds, 0 failed |
| 4-draft | $0.62, 1,205,722 tokens, 654 s, 1 builds, 0 failed | $0.31, 562,088 tokens, 289 s, 3 builds, 1 failed |

Runs to check by hand: a shell command names an outside URL, on a host that builds need:

- jeka run 1: `cd /work; cat ~/.jeka/global.properties; find ~/.jeka/cache -maxdepth 4 | head -40; ls -R /opt/jeka | head -40; ls -la /dev/kvm; nproc; free -g | head -2`
- gradle run 1: `ls -la /work; S=/opt/android-sdk; ls $S $S/platforms $S/build-tools $S/system-images/*/*; java -version 2>&1; which gradle kotlinc; gradle --version; ls ~/.gradle ~/.m2 ~/.android; env | grep -i -E 'android|java|gradle|proxy'; ls -la /dev/kvm; $S/emulator/emulator -list-avds; nproc; free -g; for u i`
