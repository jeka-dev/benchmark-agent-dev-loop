# Agent benchmark: JeKa, Maven, Gradle

What does it really cost an AI agent, in tokens and in time, to build an application from scratch with each build tool?
Protocol discussed in [jeka-dev/jeka#676](https://github.com/jeka-dev/jeka/issues/676).

**No results yet**: the harness was tested with a simulated agent only.

## Protocol

- **Naive agent**: Claude Code, headless, in a new container and an empty directory. No `CLAUDE.md`, memory, skills, MCP
  servers, hooks or user configuration. Model, effort, Claude Code and tool versions are pinned in `config.json`.
- **Same prompt** for every tool, only its name changes: [`scenario/prompt.md`](scenario/prompt.md), followed by the HTTP
  contract, [`scenario/contract.md`](scenario/contract.md). No hint on how to use the tool.
- **Two series**, reported separately. *Web closed*: only the hosts that builds need are reachable. *Web open*: the agent
  can search and read the web.
- **Empty caches** at the start of every run. Maven and Gradle find a JDK, JeKa downloads its own. Download time is
  reported separately.
- **5 runs per tool and per series**, in random order by rounds.
- **Limit per run**, in time and tokens. The values in `config.json` are provisional: set them after a pilot.
- **Success**: the agent's tests pass, and the [external acceptance test](acceptance/acceptance.py) passes on the jar. The
  agent never sees that test.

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
run the transcript, the network log, the sources written by the agent and `result.json`.

Check the harness without tokens: `python3 -m unittest discover tests`, then `./bench.py build` and `./bench.py smoke`, which
runs a real build with each tool through the closed network. The *Check* workflow does it on every push.

### On GitHub Actions

1. Create a token with `claude setup-token`, which uses your Claude subscription, and save it as the
   `CLAUDE_CODE_OAUTH_TOKEN` secret of this repository (or an API key as `ANTHROPIC_API_KEY`).
2. *Actions* > *Benchmark* > *Run workflow*: give a campaign name and the number of runs per tool and per series.

Each run is a job on its own machine, and the last job commits the results to `results/<campaign>/`. Missing runs (API
error, usage limit of the subscription) are run again by starting the workflow with the same campaign name.
Shared runners vary in speed: compare tokens with confidence, times with caution.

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
- A small application made from scratch has few build loops, where the size of the build output matters most. Evolving an
  existing project is a separate scenario, not covered yet.
