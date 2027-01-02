# Multiworld for Minecraft Java 26.4.1 — NeoForge

**Use an isolated test save.** Use NeoForge clients; two simultaneous vanilla
clients encountered a duplicate network handler on the second connection.
See [migration status](../../MIGRATION_PLAN.md) before upgrading.

## Build and install

1. Install a 64-bit JDK 25. In this directory run `./gradlew clean build`
   (`.\gradlew.bat clean build` on Windows). The root wrapper builds Fabric.
2. The module's `gradle.properties` defines the versions and compatibility ranges.
   The build produces `build/libs/multiworld-26.4.1-1.14.3.jar`. For a downloaded
   [CI artifact](https://github.com/wally720/multiworld/actions/workflows/neoforge-26.4.yml),
   extract it and compare `Get-FileHash *.jar -Algorithm SHA256` with `SHA256SUMS`.
3. Use the [official installer](https://maven.neoforged.net/releases/net/neoforged/neoforge/)
   in a new folder: `java -jar neoforge-26.4.1.7-beta-installer.jar --installServer`.
   Multiworld is built against NeoForge **26.4.1.7-beta**. The JAR declares
   Minecraft **26.4.1** (exactly) and NeoForge **26.4.1.4-beta** or later.
   Earlier NeoForge versions are binary-incompatible: `PermissionNode.PermissionResolver.resolve`
   first takes a `PermissionSetSupplier` in **26.4.1.4-beta**.
   Keep the old 26.4 installation separate.
4. Put only the new Multiworld JAR in `mods/`. Do not install the Fabric bundle
   or a separate Fantasy copy. Set `server-ip=127.0.0.1` in `server.properties`
   for local tests. Start `run.bat nogui` or `./run.sh nogui` inside that folder.
   The operator must review the [Minecraft EULA](https://aka.ms/MinecraftEULA)
   and decide whether to accept it before the server can start.

## Upgrade a copy, not the original

Stop the old server. Back up the **whole** server directory, including the
configured save, `config/multiworld`, player data, mods and server properties.
Verify that the backup restores on the old installation. Copy the save and
configuration together into an isolated test installation and match `level-name`.
Do not reuse production ports, links to live files, or external mod databases.

Compare `mw list` with the original. Check the dimension-local `multiworld-world.yml`
and legacy `config/multiworld/worlds/<namespace>/<path>.yml`. The dimension-local
file takes priority. If a world is missing, stop and inspect the logs; **do not
recreate it over its existing folder**. To roll back, restore the entire untouched
backup with its original binaries. Never open a converted save with an older server.

## RC2 travel, permissions and clock checks

Replace the previous JAR, do not install both. Existing wooden axes are no
longer wands. Obtain a marked one with `/mw portal wand`. Select corners with
left/right click; changing dimension or leaving clears the selection.
The wand, create/refresh and remove actions use `multiworld.portal.wand`,
`multiworld.portal.create` and `multiworld.portal.remove` respectively.
Grant both wand and create for portal builders. Selection limits for new
portals: 128 blocks per axis, 4096 total. Test provider-specific policies
on the intended server before granting access.

Regression checklist on disposable worlds:

1. With a normal wooden axe, clicks must not select corners. With the marked
   wand, an authorized player should see position 1 and 2. Remove permissions
   and verify wand, create, refresh and remove are denied.
2. Set a spawn on dry solid terrain. Move several hundred blocks beyond view
   distance, then run `/mw spawn`. Verify the destination with
   `/data get entity @s Pos`. Unsafe destinations must not silently succeed.
3. Configure a test portal over deep water, away from shore. Check for a
   warning and a dry landing near the destination world's spawn. If neither
   exit nor spawn is safe the portal should refuse travel. Use creative for
   initial setup of a completely empty void world; build a platform before
   sending survival players there.
4. In a flat world at Y −56, run `/mw gamerule minecraft:advance_time false`
   and `/mw time set noon`. Check for daylight and repeat `/mw time query daytime`
   after several seconds. Expect 6000 while `/mw time query daytime minecraft:overworld`
   advances. Re-enable the rule and verify the clock resumes.

## Multiworld spawns

As a player, stand on safe terrain and run `/mw setspawn` in the Overworld,
Nether, End, or a Multiworld-created dimension. This saves your block position
for `/mw spawn` and `/mw tp <id>`; it does not change vanilla respawn rules.
Vanilla spawn files live at `config/multiworld/worlds/minecraft/<path>.yml`.
Custom worlds still use their existing dimension-local or legacy metadata.

On a disposable server, set distinct spawns in all three vanilla dimensions
and a custom End world. Verify `/mw spawn` and `/mw tp <id>` before and after a
restart. For both End worlds, verify that `/mw tp` uses the saved spawn without
rebuilding the default arrival platform. Test a hazardous destination separately:
travel must find a safe landing or refuse it. These checks require a real server.

## World difficulty and borders

New worlds created with `/mw create` start on Hard. The setting is saved
with the world. Existing worlds retain their configured difficulty and legacy
worlds without a difficulty entry still load on Normal.

- `/mw border get [world]` displays the diameter in blocks.
- `/mw border set <diameter> [world]` updates that world's diameter without
  moving the center or affecting other dimensions.
- Omit the world to use the command source's dimension (normally the
  Overworld at the dedicated console). Use `recursos` for
  `multiworld:recursos`, or supply the full ID.
- By default only operators with game-master permission or the console can
  run these commands. Delegate with `multiworld.border` if needed.

## Two-player restart acceptance test

Run this matrix on NeoForge `26.4.1.7-beta`. These are **expected results**, not
recorded passes. Keep both client identities unchanged across restarts.

1. Connect A and B. Confirm B cannot create a world without permission. Grant
   both test accounts operator access. From A, `/mw create player_test NORMAL -s=1234`.
   Verify `/mw list` on both clients without reconnecting. Mark a block in the new world.
2. In the console, substitute the actual player names and initialize distinct state:

   ```text
   clear A
   clear B
   give A minecraft:emerald 3
   give B minecraft:lapis_lazuli 7
   experience set A 5 levels
   experience set A 3 points
   experience set B 11 levels
   experience set B 7 points
   ```

3. Both players run `/mw tp player_test`. Return B with `/mw tp minecraft:overworld`.
   At each checkpoint record `data get entity A Inventory`, `experience query A levels`,
   `experience query A points`, and `/mw list`; repeat for B. Confirm the same counts,
   no duplication and distinct dimensions. Run `save-all flush` then `stop`.
4. Restart, reconnect both, and compare the same data **before teleporting**.
   A should be in `player_test` and B in the overworld. Check the marker and
   exchange worlds. Recheck inventory and XP without granting anything again.
5. Only on disposable copies: verify deletion refuses occupied and vanilla worlds.
   After evacuation, confirm `mw delete player_test` twice within 20 seconds,
   restart and verify absence. Recreate with the same seed and compare terrain.
   There is no standalone regeneration command in the baseline.
