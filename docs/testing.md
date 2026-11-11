# Testing

Unit tests cover the shared code. Smoke tests run real servers in Docker against a mock of the top.gg API.

## Unit tests

```sh
./gradlew :api:test :common:test
```

They run on a Java 8 toolchain and cover config loading, credential storage, address resolution, the API client, the OAuth session (setup code exchange, refresh rotation, revocation), tick tracking and the vote webhook.

## Smoke tests

You need bash (Git Bash works on Windows) and Docker. Gradle runs on the host to build the jar, so unless `SKIP_BUILD=1` reuses a prebuilt jar, you also need a JDK 25.

```sh
# Build the jar for a target, boot the server and run every check
bash testing/smoke.sh paper-26.3

# Reuse the last built jar
SKIP_BUILD=1 bash testing/smoke.sh fabric-1.21.11
```

Each run:

1. Builds the jar with the target's Gradle arguments.
2. Starts the mock API and an `itzg/minecraft-server` container with the jar and `testing/smoke-config.properties`.
3. Runs `topgg auth` over RCON and checks the code exchange, the draft creation, the address PATCH and a metrics report.
4. Signs a vote with the mock and posts it from inside the server container to the webhook on `127.0.0.1`. On `java17`, `java21` and `java25` images the webhook binds to `0.0.0.0`, and the run checks the bind log line. It checks the `204` and the vote log line. Then it leaves the server empty for 75 seconds and checks the next metrics report. On pausing servers (`EXPECT_PAUSE=1` in the target file) it first waits up to 120 seconds for the pause line, then checks that metrics keep arriving without a tick rate while the server is paused.
5. Restarts the server and checks that metrics resume with a token refresh and no new code exchange.
6. Runs `topgg unlink`, checks the revoke, and removes the containers.

It prints `PASS`, or `FAIL` with the last log lines. The first boot downloads the server and can take up to 30 minutes for Forge.

## Targets

| Platform | Targets |
|---|---|
| Bukkit | `paper-1.8.8`, `paper-1.12.2`, `paper-1.16.5`, `paper-1.21.11`, `paper-26.3`, `spigot-26.3` |
| Fabric | `fabric-1.18.2`, `fabric-1.20.1`, `fabric-1.21.11`, `fabric-26.3` |
| Forge | `forge-1.18.2`, `forge-1.20.1`, `forge-1.21.1`, `forge-26.3` |
| NeoForge | `neoforge-1.21.1`, `neoforge-26.3` |
| Sponge | `sponge-1.21.1`, `sponge-26.3` |

Each target is one file in `testing/targets/`. It holds the Gradle arguments, the jar path, the Docker image tag and the server type and version. Add a file to test another version.

## Mock API

`testing/mock-topgg/server.py` uses the Python standard library only. It enforces the same request rules as the top.gg backend: form-encoded token requests, rotating refresh tokens that revoke the grant on reuse, one project per setup grant, and the metrics and address validation. It also exposes `GET /__requests`, `POST /__reset` and `POST /__sign-vote` for the smoke script.
