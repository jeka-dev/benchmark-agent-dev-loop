# work

Built with [JeKa](https://jeka.dev). Build commands and project conventions are in [AGENTS.md](AGENTS.md).

## Run

```shell
jeka project: build --clean
java -jar jeka-output/com.example.library.jar   # Java 21, port 8080
```

The build downloads the Bootstrap icons (network needed the first time) and embeds the `book*` ones, served under `/icons` (list: `/icons/index.json`). See `jeka-src/Custom.java`.

The `Genre` enum is generated at build time from `catalog/genres.json`, validated against `catalog/genres.schema.json`.

Each build of the jar writes `jeka-output/libraries.json` and its signature `libraries.json.p7s`, using `signing/`. Set `SIGNING_PASSWORD` for the key password. Verify with:

```shell
openssl cms -verify -binary -inform DER -in jeka-output/libraries.json.p7s -content jeka-output/libraries.json -CAfile signing/certificate.pem -purpose any -out /dev/null
```
