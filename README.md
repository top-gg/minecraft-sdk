# Top.gg Minecraft Plugin

[![Tests](https://github.com/top-gg/minecraft-sdk/actions/workflows/tests.yml/badge.svg)](https://github.com/top-gg/minecraft-sdk/actions/workflows/tests.yml)
[![Latest release](https://img.shields.io/github/v/release/top-gg/minecraft-sdk)](https://github.com/top-gg/minecraft-sdk/releases/latest)

Links your Minecraft server to top.gg, creates its draft listing, reports server metrics, and delivers votes to your plugins.

[Download](https://github.com/top-gg/minecraft-sdk/releases/latest) · [Quick start](#quick-start) · [Configuration](docs/configuration.md) · [Developer API](docs/developers.md)

## Supported platforms

| Platform | Minecraft versions |
|---|---|
| Bukkit, Spigot, Paper and forks | 1.8.8 to 26.3, one jar |
| Fabric | 1.18.2, 1.19 to 26.3 |
| Forge | 1.18.2, 1.19.2, 1.20.1, 1.21.1, 1.21.11, 26.1.2, 26.2, 26.3 |
| NeoForge | 1.21 to 26.3 |
| Sponge (SpongeVanilla, API 9 to 21) | 1.18.2, 1.19.2 to 1.19.4, 1.20.6, 1.21 to 26.3 |

Fabric, Forge, NeoForge and Sponge ship one jar per version range. The jar name ends in `+mc<version>`. Fabric, Forge and NeoForge metadata names the exact Minecraft range the jar loads on. Sponge metadata names only the SpongeAPI version. See [version ranges](docs/configuration.md#version-ranges). The plugin runs on the server only. Players need no client mod.

## Install

1. Download the jar for your platform and Minecraft version from the [latest release](https://github.com/top-gg/minecraft-sdk/releases/latest).
2. Put it in `plugins/` (Bukkit, Spigot, Paper) or `mods/` (Fabric, Forge, NeoForge, Sponge). Fabric also needs [Fabric API](https://modrinth.com/mod/fabric-api).
3. Start the server once. The plugin writes its config file with every option commented out.

## Quick start

On top.gg, click **Add Minecraft server** and copy the setup code. Then run this in the server console:

```text
# Link the server and create its draft listing on top.gg
topgg auth <code>

# Show the link status and the last metrics report
topgg info

# Show the metrics the plugin reports
topgg stats

# Remove the link (the next auth creates a new draft)
topgg unlink
```

Players need the `topgg.admin` permission (op by default) on Bukkit and Sponge, or op level 3 on Fabric, Forge and NeoForge. The console is safer, because Bukkit logs player commands, including the setup code.

After linking, the plugin reports metrics every 60 seconds: players online and max, uptime, tick rate, average tick time and world border size. Finish the listing on top.gg and submit it for review.

## Options

All options live in `config.properties`. See [configuration](docs/configuration.md) for file locations and defaults.

| Option | Use it to |
|---|---|
| `server-address` | Set the address players join with, as `host` or `host:port`. It prefills the draft. |
| `metrics-interval` | Change the seconds between metrics reports (minimum 30). |
| `webhook-enabled`, `webhook-secret` | Receive votes from top.gg and pass them to your plugins. |
| `webhook-host`, `webhook-port`, `webhook-path` | Choose where the vote endpoint listens. |
| `api-url`, `client-id` | Point the plugin at a test environment. |

## Documentation

| Page | Covers |
|---|---|
| [Configuration](docs/configuration.md) | Config keys, file locations, credentials, version ranges |
| [Developer API](docs/developers.md) | Vote listeners, webhook setup, OAuth scopes |
| [Testing](docs/testing.md) | Local test servers against a mock top.gg |

## Development

```sh
./gradlew :api:test :common:test :bukkit:build
```

Gradle 9 runs on JDK 25 and picks Java 8, 17, 21 or 25 per module. Each loader takes its Minecraft version as a `-P` property; see `testing/targets/*.env` and `.github/workflows/_build.yml` for the exact arguments.

## Built with

- **Kotlin** compiled to Java 8 bytecode for the shared code
- **OkHttp** and **Gson**, shaded and relocated into every jar
- **Fabric Loom**, **ForgeGradle**, **ModDevGradle** and **Shadow** for the platform jars

## Contributing

Open an issue, or a pull request against `develop`. `main` only receives releases. Run the tests and at least one smoke target from [testing](docs/testing.md) before you push. Commit messages follow [Conventional Commits](https://www.conventionalcommits.org/), and `feat`, `fix` and `perf` commits make up the changelog. Do not edit `CHANGELOG.md` or `modVersion`; the release workflow does that. The full code and review rules are in [AGENTS.md](AGENTS.md).

## License

[MIT](LICENSE.md).
