# Multiworld · NeoForge 26.4

**Dedicated validation in progress.** [Branch](https://github.com/wally720/multiworld/tree/migration/Neo26.4)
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
| C | B | Partial | Native command registration and execution tested. Verify wand, portals and permission providers |
| D | B | Partial | Live creation, travel, restart, unload and removal tested on both loaders |
| E | C,D | Passed on minimum | Both layouts and duplicate precedence verified with synthetic fixtures |
| F | E | Passed on both | Two NeoForge clients exchanged dimensions after restart with separate inventories and XP |
| G | F | In progress | See dedicated results below. Time, portals and survival spawn safety still need validation |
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
  The operator authorized EULA acceptance on both isolated servers.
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
The initial compilation missed a real startup failure: `SuggestionBox` rejected
the raw Brigadier `string()` argument. Use Minecraft's `StringArgument` and
`ServerOnlyCustomSuggestion` wrappers; enforce NeoForge permissions at execution.
The fifth smoke check validates both wrappers. The initial artifact from `6d3483d`
is superseded and must not be installed.

Reproduce from the repository root in PowerShell, once per version:

```powershell
$v = '26.4.0.0-beta' # then 26.4.0.34-beta
Push-Location "run/server-$v"
try { java "@libraries/net/neoforged/neoforge/$v/win_args.txt" nogui }
finally { Pop-Location }
```

The ignored `run/` installations
use offline identities for isolated loopback tests only; never expose them publicly.
Two vanilla clients hit `Duplicate handler name: neoforge:vanilla_filter` on
second login on both loaders. Use NeoForge clients for this matrix.

### Dedicated results — isolated saves, Java 25

- Both servers (`26.4.0.0-beta`, `26.4.0.34-beta`), two NeoForge clients:
  after restart A was in `player_test` with three emeralds and XP 5 + 3 points;
  B was in the overworld with seven lapis and XP 11 + 7 points. The diamond
  marker survived. Swapping dimensions preserved both inventories and XP.
- On each server create `qa_flat NORMAL -g=FLAT`, `qa_void NORMAL -g=VOID`,
  `qa_hot NETHER`, `qa_end END` with `-s=9876`. A visited each in creative,
  ran `mw info` and the console placed a gold block at 0 100 0 in each world.
  After restart all four markers matched. Double-confirming deletion of
  occupied `qa_end` failed as expected. After evacuation, double confirmation
  deleted it, and immediate recreation succeeded. This does not prove terrain parity.
- Minimum server: added a conflicting legacy entry for `qa_flat` and a legacy-only
  entry for `qa_legacy` with an existing directory. On startup the duplicate was
  logged and ignored. In-dimension seed queries returned 9876 and 4321 respectively.
- On .34, `mw difficulty hard qa_flat` persisted after restart; the other three
  remained Normal. Unknown IDs and the unmanaged overworld returned errors.
  Windows logged Netty native transport diagnostics for Linux and BSD during
  startup. Both servers completed saves and exited with code 0.

**Open risks:** cross-version terrain and player data, client suggestions for
new dimensions, portal mixin application, third-party permission
providers (including CyberPerms), and client time synchronization are not verified.
26.4 `ServerLevel.clockManager()` delegates to the server; do not assume isolated
time changes. No real-world upgrade, modpack, or production validation has run.
