# Agent development loop: JeKa, Maven, Gradle

What does it really cost an AI agent, in tokens and in time, to create an application and make it evolve with each build
tool? Protocol discussed in [jeka-dev/jeka#676](https://github.com/jeka-dev/jeka/issues/676).

**[Report](https://jeka-dev.github.io/benchmark-agent-dev-loop/)** (source: `docs/index.html`): JeKa 0.12.5, Maven and Gradle, with Opus 5.6 and
Sonnet 5.6 at medium effort, five runs per tool in the *web closed* series. The *web open* series is not measured yet with these versions.

The other folders of `results` are pilots, not to be published: `results/pilot` is limited to the creation of the application,
`results/pilot-loop` has no custom task, and the next ones have one to three runs per tool. In
`pilot-loop-6-jeka-0.12.1`, the agent went back to the released 0.12.0, and one run is counted as failed by mistake: its
tests ran in a copy of the project, where the harness didn't look.

An [Android benchmark](android/README.md), JeKa against Gradle, uses the same harness. To create an application, JeKa uses fewer tokens and takes a little less time. On a large existing application, it costs about 10 % more, and takes less time.

## Protocol

- **Naive agent**: Claude Code, headless, in a new container and an empty directory. No `CLAUDE.md`, memory, skills, MCP
  servers, hooks or user configuration. Model, effort, Claude Code and tool versions are pinned in `config.json`.
- **One session of eight steps**, in the same container. The agent doesn't know the next steps, and keeps what it learned:

  | Step | What it exercises |
  |---|---|
  | [Create](scenario/1-create.md) a Spring Boot REST API | discovery of the tool, build from scratch |
  | [CSV](scenario/2-csv.md) export and import | new dependency, new feature |
  | [Rules](scenario/3-rules.md) that change | existing tests that break |
  | [MapStruct](scenario/4-mapstruct.md) | annotation processor in the build |
  | [Concurrency](scenario/5-concurrency.md) bug report | reproduce, debug |
  | [Custom task](scenario/6-custom-build.md): fetch, check and embed resources | build logic that no plugin provides as is |
  | [Generated code](scenario/7-codegen.md) from a JSON file checked by its schema | custom task before the compilation, with libraries |
  | [Signature](scenario/8-signature.md) of the list of embedded libraries | custom task after the jar, with libraries |

  Before the last two steps, the harness adds the files of [scenario/files](scenario/files) to the project. The private key
  is a demo one, made for this benchmark: its password is in the prompt.

- **Same prompts** for every tool: only its name changes, in the first one. No hint on how to use the tool.
- **Two series**, reported separately. *Web closed*: only the hosts that builds need are reachable. *Web open*: the agent
  can search and read the web.
- **Empty caches** at the start of every run. Maven and Gradle find a JDK, JeKa downloads its own. Download time is
  reported separately.
- **An old version of Gradle** (`--gradle8`, tool `gradle8`) is an extra case, not a contender: does the agent mix up the
  versions? Its first prompt also tells to keep the installed version. A run using another one is left out of the figures.
- **One model and one effort per campaign**, those of `config.json` unless `--model` and `--effort` are given. Campaigns with
  different ones are not compared as if they were the same series.
- **5 runs per tool and per series**, in random order by rounds.
- **Limit per run**, all steps together, in time and tokens. The values in `config.json` are provisional: set them after a pilot.
- **Success**: after every step, the agent's tests pass, and the [external acceptance test](acceptance/acceptance.py) passes
  on the jar. It checks again what the previous steps asked. The agent never sees it. After the last two steps,
  the project is also built again in a copy, with a genre added, with invalid genres, and with a wrong password. The signature
  is verified with OpenSSL.

## Run it

Needs Docker, Python 3.9+, and `ANTHROPIC_API_KEY` or `CLAUDE_CODE_OAUTH_TOKEN` (from `claude setup-token`).

```shell
export ANTHROPIC_API_KEY=...
./bench.py build
./bench.py run --campaign pilot --runs 1     # 6 runs, to check the setup and the cost
./bench.py run --campaign 2026-12            # the full campaign: 30 runs
```

A campaign can be stopped and restarted: finished runs are kept. It refuses to mix models, versions, limits or prompts.
`--tools` and `--series` restrict a campaign. Results go to `results/<campaign>/`: `report.md`, `runs.csv`, and for each
run `result.json`, the network log, and for each step the transcript and the sources written by the agent.

After a change of `classify` in `bench.py` (builds, help, web), count a recorded campaign again from its transcripts with
`./bench.py reclassify --campaign <campaign>`, then run `report`.

Check the harness without tokens: `python3 -m unittest discover tests`, then `./bench.py build` and `./bench.py smoke`, which
builds a reference application with each tool through the closed network, and runs every acceptance check on it. The *Check* workflow does it on every push.

### On GitHub Actions

1. Create a token with `claude setup-token`, which uses your Claude subscription, and save it as the
   `CLAUDE_CODE_OAUTH_TOKEN` secret of this repository (or an API key as `ANTHROPIC_API_KEY`).
2. *Actions* > *Benchmark* > *Run workflow*: give a campaign name and the number of runs per tool and per series.

Each run is a job on its own machine, and the last job commits the results to `results/<campaign>/`. Missing runs (API
error, usage limit of the subscription) are run again by starting the workflow with the same campaign name.
*JeKa built from source* measures a version not released yet: the commit and the version it stands for are in
`config.json` (`jeka_source`, or `./bench.py --jeka-source ...`). Its plugins are already in the image, so it downloads
slightly less than a released version.
*Snapshot of JeKa* measures `master-SNAPSHOT` as published on Maven Central. The image is not built if JeKa or its Spring
Boot plugin comes from another commit than `jeka_snapshot` in `config.json`: update it first, and run the *Check* workflow by
hand.
The report leaves out the runs where the agent switched its project to another version of JeKa.
Shared runners vary in speed: compare tokens with confidence, times with caution.

### HTML report

`./jeka report: generate` builds `docs/index.html` from the campaigns listed in `jeka.properties` (or `campaigns="..."`). It is written in Java
(`jeka-src/report`), without dependency. Everything in it is computed from `results`, except the optional `note.txt` of a campaign, shown with
the method. Run it again after each campaign.

The *web closed* and *web open* series are shown apart, never mixed. The page shows only the series that the campaigns have. A series is left
out, with a warning, as long as one of the three tools has no finished run in it.

## How to read the measures

- **Tokens** are those reported by Claude Code. Cache reads dominate the total and are billed much less than the others:
  compare each line, not only the total. When a run is stopped by the limit, output tokens are a lower bound.
- **Read from build output, help, web** are estimates: 4 characters per token, on the first reading only.
- **Build time** is the duration of the shell commands that start a build. **Download time** counts the seconds with
  incoming traffic from package hosts, so it overlaps build time.
- **Failed builds** are detected from the exit code or the failure message of the tool.

## Known limits

- In the *web closed* series, `github.com` stays reachable, since the JDK and the Gradle wrapper are downloaded from it.
  An agent could read documentation there: the report lists the runs that name an outside URL in a shell command.
- The agent starts JeKa with a model that knows Maven and Gradle far better. This is part of what is measured.
- **Three steps of eight are custom build logic**, which JeKa, where a build is Java code, is made for, and probably Gradle
  too, more than Maven. These are real needs, but not the everyday life of every project: read the results step by step, not
  only the total.
- **Build times** (`build-times.md` of a campaign) are measured apart, without agent, on the projects it wrote: they tell how
  fast its solution builds, not only how fast it was found.
- **The JeKa documentation was completed after a pilot of this benchmark** (`pilot-0.12.3-8steps`): the agent had to read the
  sources of JeKa to generate code and to act after the jar. Both are now documented, with examples that are not those of
  the steps. Maven and Gradle got no such feedback.
- The steps are small and the application too: a large code base, or a multi-module build, is not covered.
