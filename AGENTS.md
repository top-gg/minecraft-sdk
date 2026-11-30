# Contributor guide for the top.gg Minecraft plugin

This file is for everyone who changes this repository, including coding agents that read `AGENTS.md`. It states how the project is built, reviewed and released. Reviews apply these rules, so read it before the first edit.

## Repository map

Gradle 9 multi-project build, written in Kotlin. All logic lives in `common`; the loader modules only adapt it to their platform.

| Path | Role |
| --- | --- |
| `api` | Public vote listener API (`TopggVote`, `TopggVoteListener`, `TopggVotes`). Published as `gg.top.minecraft:api`; other plugins compile against it. |
| `common` | Everything shared: linking and tokens (`auth/`), the top.gg client (`topgg/`), metrics (`metrics/`), the vote webhook (`webhook/`), config (`config/`), the `topgg` command (`command/`) and the interfaces a loader implements (`platform/`). |
| `bukkit` | One jar for Bukkit, Spigot, Paper and forks from 1.8.8 to 26.3, built against `spigot-api` 1.8.8. |
| `fabric`, `forge`, `neoforge`, `sponge` | One jar per Minecraft version range, chosen with `-PmcVersion` (Sponge also takes `-PspongeApiVersion`). |
| `testing/` | Docker smoke tests and a mock of the top.gg API. See `docs/testing.md`. |
| `docs/` | `configuration.md`, `developers.md`, `testing.md`. |

Each loader module has an entry class and a `PlatformAdapter` implementation. Anything that is not a platform call belongs in `common`, so every platform behaves the same.

## Workflow

- `develop` is the working branch. `main` only receives release commits. Base every branch on `develop`.
- Branch names: `feat/<slug>`, `fix/<slug>`, `perf/<slug>`, `refactor/<slug>`, `docs/<slug>`, `chore/<slug>`, `ci/<slug>`.
- Pull requests target `develop` and are squash-merged. The PR title becomes the commit subject and, for `feat`, `fix` and `perf`, the changelog line. Write it as a Conventional Commit.
- PR description: a short summary of what changed and why, plus `Closes #N` when it fixes an issue. No checklists, no test plan sections, no tool or assistant attribution, no `Co-Authored-By` or "Generated with" lines.
- Keep each PR to one change. Do not bundle refactors, reformatting or unrelated fixes with a feature.
- Never pass `--no-verify` or `--no-gpg-sign`.

### Commit messages

Conventional Commits, one line, no body:

```
feat(bukkit): replace the spigot modules with one plugin for 1.8.8 to 26.3
feat(common): link servers with setup codes, report metrics and verify signed vote webhooks
fix(fabric): use current sendFeedback signature
ci(actions): build every platform and minecraft version
```

- Types: `feat`, `fix`, `perf`, `refactor`, `test`, `docs`, `build`, `chore`, `ci`.
- Scopes: a module (`api`, `common`, `bukkit`, `fabric`, `forge`, `neoforge`, `sponge`), an area of `common` (`auth`, `config`, `metrics`, `webhook`, `command`), or `actions`, `release`, `testing`. Join several with commas: `fix(forge,neoforge): ...`. Cross-cutting commits may omit it.
- Start with a lowercase verb and describe the change itself. The changelog is generated from these lines and must read on its own.
- Never edit `CHANGELOG.md` or `modVersion` in `gradle.properties`. The release workflow on `main` bumps both and commits `chore(release): vX.Y.Z [skip ci]`.
- A breaking change to the `api` module bumps the major version. That is a maintainer decision; ask first.

## Checks before you push

Gradle runs on JDK 25 and picks Java 8, 17, 21 or 25 per module through toolchains. CI runs the unit tests (`.github/workflows/tests.yml`) and builds every jar in the matrix of `.github/workflows/_build.yml`.

```sh
# Unit tests, the same command CI runs
./gradlew :api:test :common:test

# One jar per loader version; the matrix in _build.yml lists every version CI builds
./gradlew :bukkit:build
./gradlew :fabric:build -PmcVersion=1.21.11
./gradlew :forge:build -PmcVersion=1.20.1
./gradlew :neoforge:build -PmcVersion=1.21.1
./gradlew :sponge:build -PmcVersion=1.21.1 -PspongeApiVersion=12.0.0
```

When you change loader code, build the oldest and the newest version of that loader at least, because the compat source sets differ between them. Then run one smoke target per platform you touched (`bash testing/smoke.sh <target>`, see `docs/testing.md`) and say in the PR which targets you ran.

## Code rules

- Write the minimum code that solves the problem. No speculative abstractions, no features nobody asked for, no configuration for hypothetical needs.
- Surgical diffs. Touch only what the task requires. No drive-by reformatting, renames or "improvements" outside the task.
- Read the neighbouring code first and match its patterns. Kotlin follows the official code style (`kotlin.code.style=official`).
- Comments explain non-obvious why. They never restate the code. No banner comments, no numbered-step comments, no commented-out code.
- No defensive layers around things that cannot fail. Let errors propagate unless there is a real recovery path.
- No dead code and no `TODO: implement` placeholders. A PR is complete or it is a draft.
- If a requirement is ambiguous, state your interpretation in the PR or ask. Do not pick silently.
- Treat the top.gg API, other repositories and upstream projects as read-only. Do not change CI or release automation as part of a feature; ask first.

### Kotlin and Java versions

- The code is Kotlin. Do not add Java sources or move code to Java without asking the maintainer.
- `api`, `common` and `bukkit` build with a Java 8 toolchain, because the Bukkit jar runs on 1.8.8 servers with Java 8. The toolchain makes the compiler reject newer JDK APIs such as `java.net.http`; do not raise it.
- Loader modules use the Java version their Minecraft version needs (17, 21 or 25). The toolchain choice sits in each `build.gradle.kts`.

### Public API

`api` is a contract with other plugins. Its classes ship inside every platform jar, and other plugins compile against the published jar.

- Public signatures use Java types only. No Kotlin function types, `Unit`, or Kotlin-only types. The platform jars relocate `kotlin` to `gg.top.minecraft.libs.kotlin`, so a Kotlin type in a signature no longer matches the shipped class, and plugins fail with `NoSuchMethodError`. Use `fun interface` for callbacks and `@JvmStatic` on `object` members. `TopggVotesTest.publicSignaturesUseOnlyJavaTypes` checks this.
- `explicitApi()` is on; give every declaration an explicit visibility.
- Adding members is fine. Changing or removing a public member breaks plugins built against the current version; ask first.
- Update `docs/developers.md` in the same PR.

### Shading and dependencies

- Every platform jar shades `common`, `api`, OkHttp, Gson and the Kotlin stdlib, relocated under `gg.top.minecraft.libs` (root `build.gradle.kts`). A new runtime dependency must be shaded and relocated the same way, or it clashes with other plugins on the server. Prefer the JDK and the libraries already shaded, and ask before adding one.
- The Bukkit jar uses the Bukkit API only, no NMS or CraftBukkit classes, so Paper loads it without remapping.

### Threading

- Server APIs run on the main thread only. `PlatformAdapter.serverInfo()` and `collectMetrics()` are main-thread calls, and vote listeners run there through `runOnMainThread`.
- Network calls and file writes run on the plugin's single executor thread (`TopggPlugin.submit`), never on the main thread. The main thread never waits for that thread.
- Shutdown never interrupts a running token call: top.gg rotates refresh tokens, and an interrupted call can lose the new one.

### Security

- Treat vote data as untrusted. `userName` and `query` are chosen by the voter. Strip control characters and `$` before logging voter text; on old Bukkit servers `$` can start a log4j lookup.
- Never log tokens, setup codes or the webhook secret. Files that hold secrets are created owner-only where POSIX permissions exist.
- The webhook verifies the signature and timestamp before it parses a body, and binds to loopback by default. Keep both.

### Minecraft versions

- Version-specific code goes into compat source sets that `build.gradle.kts` picks by `mcVersion`: `since-<version>` and `before-<version>` in Fabric, named API variants such as `eventbus6` and `eventbus7` in Forge, `compat-*` in NeoForge. Do not use reflection or runtime version checks.
- Per-version dependency versions and declared ranges live in `<loader>/gradle.properties`, keyed by `mcVersion` (for example `forgeVersion.1.20.1`).

To add a Minecraft version:

1. Add its keyed entries to `<loader>/gradle.properties`, and adjust the neighbouring range so no two jars of one loader claim the same version.
2. Add a compat source set where an API changed.
3. Add the version to the matrix in `.github/workflows/_build.yml`.
4. Add a target file in `testing/targets/` and run it.
5. Update the platform table in `README.md` and the version ranges in `docs/configuration.md`.

## Tests

- Unit tests use JUnit 5 and live in `api/src/test/kotlin` and `common/src/test/kotlin`, in the package of the code they test. HTTP tests run against a JDK `HttpServer` on `127.0.0.1` (`TestSupport.kt`) and never reach the network.
- Test behaviour, boundaries, state transitions and error paths. Do not pin log wording or incidental defaults. Never delete or skip a test to make it pass.
- The smoke tests run real servers in Docker against `testing/mock-topgg/server.py`. The mock uses the Python standard library only and enforces the same request rules as the top.gg backend. When the plugin's use of the API changes, update the mock in the same PR.
- Never commit tokens, setup codes, webhook secrets or server data. `testing/run/` is ignored for that reason.

## Documentation

- Update the docs in the same PR as a user-facing change: `README.md` for platforms, commands and options, `docs/configuration.md` for config keys and version ranges, `docs/developers.md` for the API, `docs/testing.md` for smoke targets. A new config key also goes into the commented template `common/src/main/resources/gg/top/minecraft/config.properties`.
- Style: short sentences, simple words, present tense, imperative where it instructs. State what and why, then stop. No hype words, no emoji. No em dashes or en dashes as punctuation; use periods, commas or parentheses.
- Keep the README compact and in its current section order. Details belong in `docs/`.

## Releases

Maintainers fast-forward `main` to `develop` to release. `.github/workflows/release.yml` then bumps `modVersion`, writes `CHANGELOG.md`, tags `vX.Y.Z`, creates the GitHub release and attaches every jar. Contributors never touch any of this.
