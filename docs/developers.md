# Developer API

Other plugins and mods can react to top.gg votes, for example to give rewards. Votes reach the server through a signed webhook, and the plugin hands each one to your listener on the server main thread.

## Receive votes

1. On top.gg, open your project's webhook settings, add a webhook pointing at your server, and copy the secret (it starts with `whs_`).
2. In `config.properties` set:

   ```properties
   webhook-enabled=true
   webhook-secret=whs_...
   ```

3. Restart the server. The endpoint listens on `127.0.0.1:8080/webhook` unless you change `webhook-host`, `webhook-port` or `webhook-path`.

top.gg only delivers to `https` URLs, so put the endpoint behind a reverse proxy or tunnel that terminates TLS and forwards to the port above. The default binds to `127.0.0.1`, so run the proxy on the same host. Set `webhook-host` to `0.0.0.0` only when the proxy runs on another host or container. On Java versions without an HTTP header size limit (Java 8 and some older Java 11 to 21 builds) the endpoint refuses to start unless `webhook-host` is a loopback address. Requests are cut off after 10 seconds unless the JVM already sets `-Dsun.net.httpserver.maxReqTime`. Servers that run other plugins with built-in HTTP servers can pass `-Dsun.net.httpserver.maxReqTime=10` on the java command line to be sure.

The plugin checks the `x-topgg-signature` header (HMAC-SHA256 over the timestamp and the raw body) and rejects requests older or newer than 5 minutes. It answers `204` right away, ignores a vote id it already delivered, and logs `<name> voted on top.gg.` for every vote. A test delivery from top.gg is logged and not passed to listeners.

On vanilla-based servers for Minecraft 1.21.2 or later, an empty server pauses after 60 seconds. While it is paused, metrics keep reporting without a tick rate.

## Listen for votes

Depend on the `api` module only at compile time. The top.gg plugin ships the classes at runtime.

```sh
# Install the api jar into your local Maven repository
./gradlew :api:publishToMavenLocal
```

```kotlin
// build.gradle.kts of your plugin
repositories { mavenLocal() }
dependencies { compileOnly("gg.top.minecraft:api:1.0.0") }
```

Each release also attaches the api jar and its sources as `api-<version>.jar` and `api-<version>-sources.jar`.

```java
import gg.top.minecraft.api.TopggVote;
import gg.top.minecraft.api.TopggVoteListener;
import gg.top.minecraft.api.TopggVotes;

public final class Rewards {
    private final TopggVoteListener listener = this::onVote;

    public void enable() {
        TopggVotes.addListener(listener);
    }

    public void disable() {
        TopggVotes.removeListener(listener);
    }

    private void onVote(TopggVote vote) {
        // Runs on the server main thread. A vote link like ...?player=Notch arrives in getQuery().
        String player = vote.getQuery().get("player");
        if (player == null || !player.matches("^[A-Za-z0-9_]{3,16}$")) {
            return;
        }
        // Build any command from the validated name only.
    }
}
```

`TopggVote` carries `getId`, `getProjectId`, `getUserId`, `getUserPlatformId`, `getUserName`, `getWeight` (2 on weekends), `getCreatedAt`, `getExpiresAt` and `getQuery`. `getUserPlatformId` and `getUserName` can be null. Kotlin plugins read them as properties (`vote.userName` is a `String?`) and can pass a lambda: `TopggVoteListener { vote -> ... }`.

Rules:

- Do not shade the api into your jar. A shaded copy has its own listener list and never receives votes.
- Remove your listener when your plugin disables.
- Do not call `TopggVotes.publish`. Only the top.gg plugin calls it.
- On Bukkit, add `depend: [Topgg]` (or `softdepend`) to your `plugin.yml` so the classes are loaded first.
- On hybrid servers that load both Bukkit plugins and mods, install only one top.gg jar.
- `getQuery()` and `getUserName()` are controlled by the voter, so treat them as untrusted. Check a player name against `^[A-Za-z0-9_]{3,16}$` before you use it, and never build console commands from unvalidated values.

## OAuth scopes

The top.gg setup code must grant these scopes. The plugin refuses a code that lacks the first two.

| Scope | Used for |
|---|---|
| `user.projects.write` | Create the draft Minecraft server project |
| `project.metrics.write` | Report metrics |
| `project.information.write` | Prefill the server address on the draft (optional) |

The plugin exchanges the code with grant type `urn:topgg:params:oauth:grant-type:setup_code` at `POST {api-url}/oauth2/token`, then calls `POST /users/@me/projects`, `PATCH /projects/{id}` and `PATCH /projects/{id}/metrics`.
