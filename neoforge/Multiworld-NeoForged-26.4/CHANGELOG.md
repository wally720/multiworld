# Multiworld for NeoForge 1.14.4

- `/mw setspawn` now saves custom spawns in the Overworld, Nether, and End across server restarts. Teleporting to the End uses its saved spawn unless explicit destination coordinates are provided. NeoForge's existing safe travel and landing checks remain in place.
- Adapted the vanilla spawn fixes from [upstream Multiworld PR #193](https://github.com/IsaiahMC/multiworld/pull/193) without merging the full Fabric PR.
- Compatibility is unchanged: Minecraft 26.4.1, built against NeoForge 26.4.1.7-beta, with a minimum of NeoForge 26.4.1.4-beta. To upgrade from 1.14.3, stop the server, replace the old mod JAR, and restart with your existing worlds and configuration.
- Dedicated-server tests with synthetic players passed 48 checks before restart and 35 after. Coverage included spawn commands, persistence, safe teleportation across vanilla and custom dimensions, explicit coordinate precedence, and six real portal transitions. No client GUI was tested.
