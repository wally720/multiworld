package me.isaiah.multiworld.command;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.function.Supplier;

import me.isaiah.multiworld.MultiworldMod;
import me.isaiah.multiworld.Utils;
import me.isaiah.multiworld.config.FileConfiguration;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;

/** Persisted Multiworld command spawn positions. */
final class SpawnConfig {
    private static final String SPAWN_POS = "spawnpos";

    private SpawnConfig() {}

    static void save(Identifier id, BlockPos spawn) throws IOException {
        Path vanilla = vanillaFile(id);
        FileConfiguration config;
        if (vanilla != null) {
            Files.createDirectories(vanilla.getParent());
            if (Files.exists(vanilla, LinkOption.NOFOLLOW_LINKS)
                    && !Files.isRegularFile(vanilla, LinkOption.NOFOLLOW_LINKS)) {
                throw new IOException("Not a spawn configuration file: " + vanilla);
            }
            config = new FileConfiguration(vanilla.toFile());
        } else {
            config = Utils.getConfigOrNull(id);
        }
        if (config == null) {
            throw new IOException("No Multiworld configuration for " + id);
        }
        config.set(SPAWN_POS, spawn.asLong());
        config.save();
    }

    static BlockPos resolve(Identifier id, Supplier<BlockPos> fallback) {
        try {
            Path vanilla = vanillaFile(id);
            if (vanilla != null) {
                if (Files.isRegularFile(vanilla, LinkOption.NOFOLLOW_LINKS)) {
                    Object value = new FileConfiguration(vanilla.toFile()).getObject(SPAWN_POS);
                    if (value instanceof Integer || value instanceof Long) {
                        return BlockPos.of(((Number) value).longValue());
                    }
                }
            } else {
                FileConfiguration config = Utils.getConfigOrNull(id);
                if (config != null && config.is_set(SPAWN_POS)) {
                    return BlockPos.of(config.getLong(SPAWN_POS));
                }
            }
        } catch (IOException e) {
            MultiworldMod.LOGGER.warn("Could not read spawn for {}", id, e);
        }
        return fallback.get();
    }

    private static Path vanillaFile(Identifier id) {
        if (!Util.OVERWORLD_ID.equals(id) && !Util.THE_NETHER_ID.equals(id) && !Util.THE_END_ID.equals(id)) {
            return null;
        }
        // Keep these spawn-only files out of the custom world metadata lookup.
        return Util.get_platform_config_dir().toPath().resolve("multiworld/worlds/minecraft")
                .resolve(id.getPath() + ".yml");
    }
}
