# work

Built with [JeKa](https://jeka.dev). Build commands and project conventions are in [AGENTS.md](AGENTS.md).

## Run

```shell
jeka project: build --clean
java -jar jeka-output/com.example.library.jar   # Java 21, port 8080
```

The build downloads the Bootstrap icons (network needed the first time) and embeds the `book*` ones, served under `/icons` (list: `/icons/index.json`). See `jeka-src/Custom.java`.

The `Genre` enum is generated at build time from `catalog/genres.json`, validated against `catalog/genres.schema.json`.
