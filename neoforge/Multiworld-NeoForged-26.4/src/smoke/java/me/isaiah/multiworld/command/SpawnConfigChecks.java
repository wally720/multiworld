package me.isaiah.multiworld.command;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;

import me.isaiah.multiworld.Utils;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;

/** Checks the spawn command's persistence and lazy destination selection without running a server. */
public final class SpawnConfigChecks {
    public static void main(String[] args) throws Exception {
        Path directory = Path.of("config/multiworld/worlds/minecraft");
        BlockPos fallback = new BlockPos(100, 50, 0);
        AtomicInteger fallbackCalls = new AtomicInteger();
        Identifier[] dimensions = {Util.OVERWORLD_ID, Util.THE_NETHER_ID, Util.THE_END_ID};
        BlockPos[] targets = {new BlockPos(-12345, -56, 456), new BlockPos(64, 71, -300), BlockPos.ZERO};

        for (Identifier id : dimensions) {
            expect(fallback, SpawnConfig.resolve(id, () -> {
                fallbackCalls.incrementAndGet();
                return fallback;
            }), "missing spawn for " + id);
        }
        expect(3, fallbackCalls.get(), "fallback calls without a configured spawn");
        expect(false, Files.exists(Path.of("config")), "passive lookup must not create configuration");

        for (int i = 0; i < dimensions.length; i++) {
            Identifier id = dimensions[i];
            SpawnConfig.save(id, targets[i]);
            expect("spawnpos: " + targets[i].asLong() + "\n", Files.readString(file(directory, id)),
                    "persisted packed position for " + id);
            expect(null, Utils.getConfigOrNull(id), "vanilla spawn is not world metadata for " + id);
        }
        System.out.println("PASS independent vanilla spawn files and side-effect-free default lookup");

        for (int i = 0; i < dimensions.length; i++) {
            expect(targets[i], SpawnConfig.resolve(dimensions[i], () -> {
                throw new AssertionError("Saved spawn must bypass the fallback (including the End platform)");
            }), "saved destination for " + dimensions[i]);
        }
        Identifier end = Util.THE_END_ID;
        Path endFile = file(directory, end);
        Files.writeString(endFile, "# admin note\nspawnpos: 0\n");
        SpawnConfig.save(end, targets[0]);
        expect("# admin note\nspawnpos: " + targets[0].asLong() + "\n", Files.readString(endFile),
                "existing spawn is updated without losing other content");
        expect(targets[0], SpawnConfig.resolve(end, () -> fallback), "updated End position reloaded from disk");
        System.out.println("PASS saved spawn bypasses default destination and updates reload from disk");

        Identifier unsupported = Identifier.parse("minecraft:other");
        try {
            SpawnConfig.save(unsupported, fallback);
            throw new AssertionError("Unsupported vanilla ID accepted");
        } catch (IOException expected) {
            expect("No Multiworld configuration for minecraft:other", expected.getMessage(), "unknown dimension error");
        }
        expect(false, Files.exists(file(directory, unsupported)), "rejected ID leaves no file");
        expect("# admin note\nspawnpos: " + targets[0].asLong() + "\n", Files.readString(endFile),
                "rejected ID leaves the current spawn unchanged");
        System.out.println("PASS unsupported vanilla dimensions stay unconfigured");
    }

    private static Path file(Path directory, Identifier id) {
        return directory.resolve(id.getPath() + ".yml");
    }

    private static void expect(Object expected, Object actual, String context) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError(context + ": expected " + expected + ", got " + actual);
        }
    }
}
