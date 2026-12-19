package me.isaiah.multiworld.config;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;

public class FileConfigurationSelfTest {
    public static void main(String[] args) throws IOException {
        Path directory = Files.createTempDirectory("multiworld-config-test");
        Path metadata = directory.resolve("world.yml");
        try {
            FileConfiguration config = new FileConfiguration(metadata.toFile());
            config.set("extra.deep.code", "001");
            config.set("extra_other.flag", true);
            config.set("extra.label", "custom:value");
            config.set("gamerule_minecraft:keep_inventory", true);
            config.set("seed", Long.MIN_VALUE);
            config.saveNew();
            String original = Files.readString(metadata);

            config.set("environment", "NORMAL");
            try {
                config.saveNew();
                throw new AssertionError("Duplicate create succeeded");
            } catch (FileAlreadyExistsException expected) {
                check(original.equals(Files.readString(metadata)), "Duplicate create changed metadata");
            }

            config = new FileConfiguration(metadata.toFile());
            config.set("extra.newField", "kept");
            config.save();
            config = new FileConfiguration(metadata.toFile());
            check("001".equals(config.getString("extra.deep.code")), "Unknown nested value changed");
            check("custom:value".equals(config.getString("extra.label")), "Colon value changed");
            check(config.getBoolean("extra_other.flag"), "Sibling section was lost");
            check(config.getBoolean("gamerule_minecraft:keep_inventory"), "Namespaced rule lost");
            check(config.getLong("seed") == Long.MIN_VALUE, "Seed truncated");
            check(!config.getSection("extra").containsKey("flag"), "Sibling matched section prefix");
            check("fallback".equals(config.getOrDefault("missing", "fallback")), "Default was ignored");

            String unsupported = "environment: NORMAL\nunsupported line\n";
            Files.writeString(metadata, unsupported);
            config = new FileConfiguration(metadata.toFile());
            try {
                config.save();
                throw new AssertionError("Unsupported config was rewritten");
            } catch (IOException expected) {
                check(unsupported.equals(Files.readString(metadata)), "Failed save changed original bytes");
            }
        } finally {
            Files.deleteIfExists(metadata);
            Files.delete(directory);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
