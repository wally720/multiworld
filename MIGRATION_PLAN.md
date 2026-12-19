# Multiworld · NeoForge 26.4

**Blocked at dedicated-server startup.** [Branch](https://github.com/wally720/multiworld/tree/migration/Neo26.4)
· [Commits](https://github.com/wally720/multiworld/compare/ce7f397...migration/Neo26.4)
· [Installation, rollback and two-player test](neoforge/Multiworld-NeoForged-26.4/README.md).
No merge, production saves or stable publication.

## Baseline and audit

No tags or GitHub releases in this fork. [Modrinth](https://api.modrinth.com/v2/project/multiworld/version)
lists 1.13.1 as release (`0fa371a`, version and pre-publication timestamp) and
1.14.2 as beta. Started at 1.13.1 and fast-forwarded to `ce7f397` to retain
permission fixes (`33c2338`), portals, time and info (`568e155`) and Mojmap (`7e64951`).

`settings.gradle` builds Fabric and Common, not the historical Forge/NeoForge
projects. CI targets Fabric; no tracked test suite. Fabric 26.3 preprocesses Common
and 26.1 sources and loads Fantasy, Fabric API, permissions and iCommon. The old
NeoForge 1.21.10 module embeds a mapped Fantasy fork. Neither binary is a 26.4
dependency. Keep historical targets intact. Use a standalone ModDevGradle build,
shared commands/configuration and a NeoForge `ICreator` adapter.

Assume one server thread, multiple players and dimensions. Inspect these boundaries first:

1. `Utils.searchForWorlds` and `MultiworldMod.on_server_started` discover both
   `dimensions/<namespace>/<path>/multiworld-world.yml` and legacy
   `config/multiworld/worlds/<namespace>/<path>.yml`. Duplicate or malformed
   records must not generate replacement terrain. Never follow a link into another save.
2. `DeleteCommand` deletes the legacy file before the backend succeeds. Validate
   ownership, confirmation, paths and occupancy before any destructive operation.
   Test only disposable copies. No standalone unload or regenerate command in the dispatcher.
3. `ServerLevel` now takes storage, level data, key, stem, spawners and a time flag
   after server/executor (verified with `javap` on Mojang 26.4). Check seed use
   during chunk construction, level registration, save/close and player reconnect.
   Replace old Yarn names and Fabric callbacks; preserve permission nodes and portal destinations.

## Work and acceptance

| ID | Requires | State | Work and required evidence |
|---|---|---|---|
| A | — | Audited `567dff2` | Inventory, version checks, risks above; review integration during port |
| B | A | Passed `2aec30f` | `wrapper processResources createMinecraftArtifacts`: 3 executed; inspected both ranges and expanded version in generated TOML |
| C | B | Compiled only `daa2c5a`, `676dfe0`, `6a1d5d5` | Native rules, commands, lifecycle, permissions, wand and dimension-aware portal destination hook. Verify in game |
| D | B | Compiled only `676dfe0` | Native seeded stems, level map, tickets, rules, difficulty, spawn, travel, unload and removal. `compileJava` passed on minimum |
| E | C,D | Partial `58a2177`, `51dc4d9` | Config self-test passed. Verify both layouts and duplicate handling with a real restart |
| F | E | Blocked | Same JAR detected on both dedicated servers; EULA stops startup. Two-player travel, inventory/XP, restart, reconnect and non-OP denial not run |
| G | F | Pending | Check normal/flat/void/nether/end, markers across restart, time, info, gamerules, difficulty, spawn, portals, confirmed deletion and recreation |
| H | G | Partial `023b782` | Branch-only CI uploads test JAR and SHA-256. No release until runtime matrix passes |

Run focused checks per change. Reserve the full matrix for closure. A green build
does not pass F–H. Restore a stopped server's entire backup (including config,
player data and old binaries) rather than downgrading a converted world.

## Evidence

- [Mojang manifest](https://piston-meta.mojang.com/mc/game/version_manifest_v2.json): 26.4 release, 2026-12-08.
- [NeoForge Maven](https://maven.neoforged.net/releases/net/neoforged/neoforge/maven-metadata.xml):
  POMs for `26.4.0.0-beta` and `26.4.0.34-beta` both require NeoForm `26.4-1`;
  `26.4.1.3-beta` requires `26.4.1-1` and is not a test target.
- [Official MDK](https://github.com/NeoForgeMDKs/MDK-26.4-ModDevGradle):
  Gradle 9.2.1, ModDevGradle 2.0.150, Java 25 (local Temurin 25.0.5).
  Compile against the minimum. Runtime NeoForge `[26.4.0.0-beta,)`, Minecraft `[26.4]`.
- Both official installer SHA-256 checks and `--installServer` passed.
  `--initSettings` stops at the EULA on both targets. No acceptance assumed.
- `FileConfigurationSelfTest` checks exclusive creation, nested fields, defaults,
  numeric text, long seeds, namespaced rules and preservation after refused writes.
  New files require hard links; replacement requires atomic moves on the same filesystem.
- Removal requires the physical server console twice within 20 s. Refuse unmanaged
  or occupied levels. Close and detach to `.multiworld-delete-*` under the save
  before erasing. On failure, stop and inspect staging and backups before retrying.
- `gradlew smokeTest`: passed configuration checks, protected IDs, invalid paths
  and `e:` / `w:` destination parsing. Startup no longer rewrites custom translations;
  checked by comparing an isolated `i18n.yml` byte-for-byte. Does not launch Minecraft.

## Test report — 2026-12-19

`445c448` preserves translations. `6d3483d` normalizes packaged resources.
Local `gradlew.bat clean build` passed: 8 executed tasks, four smoke check groups.
No JUnit tests were discovered. [GitHub Actions on Linux](https://github.com/wally720/multiworld/actions/runs/50533356692)
passed; the [downloaded test artifact](https://github.com/wally720/multiworld/actions/runs/50533356692/artifacts/17327569300)
was hashed independently and matched the local Windows build byte-for-byte.

Local file: `Multiworld-NeoForged-26.4-1.14.2-rc.1.jar`.
SHA-256: `57a67891841b0a25cbba6dd5d6265d84402c68e7029110210860efdae87dbdbf`.

| Dedicated installation | JAR digest | FML discovery | Server ready |
|---|---|---|---|
| `26.4.0.0-beta` | matches | `Multiworld 1.14.2-rc.1 (multiworld)` | No, exit 1 |
| `26.4.0.34-beta` | matches | `Multiworld 1.14.2-rc.1 (multiworld)` | No, exit 1 |

Reproduce from the repository root in PowerShell, once per version:

```powershell
$v = '26.4.0.0-beta' # then 26.4.0.34-beta
Push-Location "run/server-$v"
try { java "@libraries/net/neoforged/neoforge/$v/win_args.txt" nogui }
finally { Pop-Location }
```

Both `logs/latest.log` files report `You need to agree to the EULA in order to run the server.`
Both generated `eula.txt` files remain `eula=false`. Only the operator can accept.
The two local 26.4 client instances attempted loopback connections with no server
listening. No login or functional test passed. The ignored `run/` installations
use offline identities for isolated loopback tests only; never expose them publicly.

**Open risks:** cross-version terrain and player data, live dimension discovery by
connected clients, portal mixin application, unload and delete, third-party permission
providers (including CyberPerms), and client time synchronization are not verified.
26.4 `ServerLevel.clockManager()` delegates to the server; do not assume isolated
time changes. No real-world upgrade, modpack, or production validation has run.
