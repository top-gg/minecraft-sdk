# Top.gg Minecraft Plugin

Server-side plugin/mod that integrates your Minecraft server with [Top.gg](https://top.gg). Automatically reports server statistics and provides webhook support for vote events.

## Features

- Automatic server stats reporting (player count, TPS, version, MOTD)
- Built-in HTTP server for receiving Top.gg webhook events
- Developer API for listening to vote events and granting rewards
- Server-side only — no client mod required

## Supported Platforms

| Platform | Minecraft Versions | Min. Java |
|----------|-------------------|-----------|
| **Spigot / Paper** | 1.17 — 1.21.4 | Java 21 |
| **Spigot / Paper (Legacy)** | 1.16.5 | Java 8 |
| **Fabric** | 1.18.2 — 1.21.4 | Java 17 |
| **Forge** | 1.18.2 — 1.20.1 | Java 17 |
| **NeoForge** | 1.21 — 1.21.4 | Java 21 |
| **Sponge** | 1.18.2 — 1.21.4 | Java 21 |

## Installation

1. Download the JAR for your platform from [Releases](../../releases)
2. Place it in your server's `plugins/` (Spigot/Sponge) or `mods/` (Fabric/Forge/NeoForge) folder
3. Start the server — a default config will be generated
4. Edit `topgg-config.toml` and add your Top.gg API token
5. Restart the server

### Configuration

```toml
[api]
apiToken = "your-token-here"
baseUrl = "https://top.gg/api"

[http]
port = 8080

[reporting]
intervalTicks = 1200
```

The config file is located at:
- **Spigot / Paper** — `plugins/Topgg/topgg-config.toml`
- **Fabric / Forge / NeoForge / Sponge** — `config/topgg/topgg-config.toml`

## Commands

| Command | Description |
|---------|-------------|
| `/topgg` | Display current server statistics |

## Developer API

The `api` module can be used by other plugins and mods to listen for Top.gg events, such as granting rewards when a player votes.

### Dependency

Add the `api` artifact as a compile-only dependency. It targets **Java 8** for maximum compatibility.

**Gradle (Kotlin DSL):**
```kotlin
dependencies {
    compileOnly("gg.top.minecraft:api:<version>")
}
```

### Listening for Events

```java
TopggProvider.get().getEventBus().subscribe(VoteEvent.class, event -> {
    // Grant the voter a reward
    String userId = event.getUserId();
});
```

## Building from Source

Requires **Java 21** (for all platform builds).

```bash
# Build all platforms
./gradlew build

# Build a specific platform
./gradlew :fabric:build
./gradlew :spigot:build
./gradlew :forge:build
./gradlew :neoforge:build
./gradlew :sponge:build
```

## Project Structure

```
topgg-minecraft/
├── api/            # Public API for third-party integrations (Java 8)
├── common/         # Shared platform-agnostic logic
├── spigot/         # Spigot / Paper (1.17+)
├── spigot-legacy/  # Spigot / Paper (1.16.5)
├── fabric/         # Fabric
├── forge/          # Forge
├── neoforge/       # NeoForge
└── sponge/         # Sponge
```
