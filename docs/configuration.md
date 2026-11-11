# Configuration

The plugin works without any configuration. Edit `config.properties` only to change a default, then restart the server.

## File locations

| Platform | Config | Credentials |
|---|---|---|
| Bukkit, Spigot, Paper | `plugins/Topgg/config.properties` | `plugins/Topgg/credentials.properties` |
| Fabric, Forge, NeoForge | `config/topgg/config.properties` | `topgg/credentials.properties` |
| Sponge | `config/topgg/config.properties` | `topgg/credentials.properties` |

The first start writes `config.properties` with every key commented out and its default shown. Remove the leading `#` to change a value. A blank value uses the default.

## Keys

| Key | Default | Use it to |
|---|---|---|
| `api-url` | `https://top.gg/api/v1` | Point the plugin at another top.gg environment. |
| `client-id` | `907616700175613952` | Use another OAuth client, for example on a test environment. |
| `metrics-interval` | `60` | Set the seconds between metrics reports. Values below 30 become 30. |
| `server-address` | unset | Set the address players join with, as `host`, `host:port` or `[ipv6]:port`. |
| `webhook-enabled` | `false` | Start the local vote endpoint. Needs `webhook-secret`. |
| `webhook-host` | `127.0.0.1` | Choose the interface the vote endpoint binds to. |
| `webhook-port` | `8080` | Choose the port of the vote endpoint. |
| `webhook-path` | `/webhook` | Choose the URL path of the vote endpoint. |
| `webhook-secret` | unset | Set the secret top.gg signs votes with (starts with `whs_`). |

Booleans accept `true` or `false` in any case. An invalid value (not a number, or a boolean other than `true` or `false`) makes the plugin log the key and stay inactive until you fix it and restart the server.

The vote endpoint binds to `127.0.0.1` by default, so put a TLS reverse proxy or tunnel on the same host in front of it. Set `webhook-host` to `0.0.0.0` only when the proxy runs on another host or container. On Java versions without an HTTP header size limit (Java 8 and some older Java 11 to 21 builds) the endpoint refuses to start unless `webhook-host` is a loopback address. Requests are cut off after 10 seconds unless the JVM already sets `-Dsun.net.httpserver.maxReqTime`. Servers that run other plugins with built-in HTTP servers can pass `-Dsun.net.httpserver.maxReqTime=10` on the java command line to be sure.

## Server address

`/topgg auth` sends the server address to top.gg once, to prefill the draft. It uses `server-address` when set. Otherwise it uses `server-ip` from `server.properties` if that is a public IP address. If neither applies, it sends no address and you set it on top.gg. A `server-address` without a port uses the server's own port.

Changing `server-address` later does not update top.gg. Edit the address on top.gg instead.

## Credentials

`credentials.properties` holds the link to your top.gg project: an installation id, the project id, and the OAuth tokens. The plugin writes it atomically and, on Linux and macOS, readable by the owner only.

Do not copy this file to another server or commit it. top.gg rotates the refresh token on every use, so two servers sharing one file soon revoke the link for both. On mod loaders it lives outside `config/` so modpacks and server packs do not ship it.

If the link is revoked (for example, you removed the integration on top.gg), the plugin deletes the file and logs that you need to run `/topgg auth <code>` again. That creates a new draft. `/topgg unlink` does the same on purpose.

## Version ranges

Fabric, Forge and NeoForge jars load only on the Minecraft versions in their metadata. Sponge jars carry only the SpongeAPI version, so for Sponge the table lists the Minecraft versions each API runs on.

| Platform | Jar | Minecraft |
|---|---|---|
| Fabric | `+mc1.18.2` | 1.18.2 |
| Fabric | `+mc1.19.4` | 1.19 to 1.19.4 |
| Fabric | `+mc1.20.1` | 1.20 to 1.21.10 |
| Fabric | `+mc1.21.11` | 1.21.11 |
| Fabric | `+mc26.3` | 26.1 to 26.3 |
| Forge | `+mc1.18.2` | 1.18.2 |
| Forge | `+mc1.19.2` | 1.19.2 |
| Forge | `+mc1.20.1` | 1.20.1 |
| Forge | `+mc1.21.1` | 1.21.1 |
| Forge | `+mc1.21.11` | 1.21.11 |
| Forge | `+mc26.1.2` | 26.1.2 |
| Forge | `+mc26.2` | 26.2 |
| Forge | `+mc26.3` | 26.3 |
| NeoForge | `+mc1.21.1` | 1.21 to 1.21.10 |
| NeoForge | `+mc1.21.11` | 1.21.11 |
| NeoForge | `+mc26.3` | 26.1 to 26.3 |
| Sponge | `+mc1.18.2` (API 9) | 1.18.2 |
| Sponge | `+mc1.19.4` (API 10) | 1.19.2 to 1.19.4 |
| Sponge | `+mc1.20.6` (API 11) | 1.20.6 |
| Sponge | `+mc1.21.1` (API 12) | 1.21 to 1.21.1 |
| Sponge | `+mc1.21.3` (API 13) | 1.21.2 to 1.21.3 |
| Sponge | `+mc1.21.4` (API 14) | 1.21.4 |
| Sponge | `+mc1.21.5` (API 15) | 1.21.5 |
| Sponge | `+mc1.21.8` (API 16) | 1.21.6 to 1.21.8 |
| Sponge | `+mc1.21.10` (API 17) | 1.21.9 to 1.21.10 |
| Sponge | `+mc1.21.11` (API 18) | 1.21.11 |
| Sponge | `+mc26.1.2` (API 19) | 26.1 to 26.1.2 |
| Sponge | `+mc26.2` (API 20) | 26.2 |
| Sponge | `+mc26.3` (API 21) | 26.3 |

The Bukkit jar is a single file for every version from 1.8.8 to 26.3. Sponge does not refuse a jar built for another API version, so pick the one that matches your server.
