package me.isaiah.multiworld.neoforge;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import me.isaiah.multiworld.ICreator;
import me.isaiah.multiworld.MultiworldMod;
import me.isaiah.multiworld.Utils;
import me.isaiah.multiworld.command.CreateCommand;
import me.isaiah.multiworld.command.Util;
import me.isaiah.multiworld.command.SpawnCommand;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.TicketStorage;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.dimension.BuiltinDimensionTypes;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.flat.FlatLayerInfo;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.world.chunk.ForcedChunkManager;
import net.neoforged.neoforge.event.level.LevelEvent;

public final class NeoForgeWorldCreator implements ICreator, SpawnCommand.SafeTravel {
    private final Map<ResourceKey<Level>, MultiworldLevel> managed = new HashMap<>();
    private final Set<ResourceKey<Level>> unloaded = new HashSet<>();
    private MinecraftServer owner;

    @Override
    public Difficulty newWorldDifficulty() {
        return Difficulty.HARD;
    }

    @Override
    public ServerLevel create_world(String id, Identifier dimensionType, ChunkGenerator generator, Difficulty difficulty, long seed) {
        MinecraftServer server = server();
        ResourceKey<Level> key = worldKey(id);
        ServerLevel existing = server.getLevel(key);
        if (existing != null) {
            if (existing == managed.get(key)) {
                return existing;
            }
            throw new IllegalStateException("Dimension already belongs to another world: " + id);
        }
        if (managed.containsKey(key)) {
            throw new IllegalStateException("Dimension did not close cleanly: " + id);
        }

        Path path = dimensionPath(server, key);
        checkOverlap(server, key, path);
        try {
            checkStoragePath(server, path);
        } catch (IOException e) {
            throw new IllegalStateException("Unsafe dimension storage: " + id, e);
        }
        var type = server.registryAccess().lookupOrThrow(Registries.DIMENSION_TYPE)
                .getOrThrow(ResourceKey.create(Registries.DIMENSION_TYPE, dimensionType));
        LevelStem stem = new LevelStem(type, Objects.requireNonNull(generator, "generator"), OptionalLong.of(seed));
        MultiworldLevel world = new MultiworldLevel(server, key, stem, difficulty);
        managed.put(key, world);
        unloaded.remove(key);
        server.levels.put(key, world);
        TicketStorage tickets = world.getDataStorage().get(TicketStorage.TYPE);
        if (tickets != null) {
            tickets.activateAllDeactivatedTickets();
            ForcedChunkManager.activateAllDeactivatedTickets(world, tickets);
        }
        NeoForge.EVENT_BUS.post(new LevelEvent.Load(world));
        return world;
    }

    @Override
    public void set_difficulty(String id, Difficulty difficulty) {
        MinecraftServer server = server();
        ResourceKey<Level> key = worldKey(id);
        MultiworldLevel world = requireManaged(server, key);
        if (world == null || server.getLevel(key) != world) {
            throw new IllegalStateException("Dimension is not loaded: " + id);
        }
        world.setDifficulty(difficulty);
    }

    public void unloadWorld(String id) {
        MinecraftServer server = server();
        ResourceKey<Level> key = worldKey(id);
        unload(server, key, requireManaged(server, key));
    }

    @Override
    public void delete_world(String id) {
        MinecraftServer server = server();
        ResourceKey<Level> key = worldKey(id);
        MultiworldLevel world = requireManaged(server, key);
        Path path = dimensionPath(server, key);
        Identifier name = key.identifier();
        Path legacyConfig = Util.get_platform_config_dir().toPath().toAbsolutePath().normalize()
                .resolve("multiworld/worlds").resolve(name.getNamespace()).resolve(name.getPath() + ".yml");
        checkOverlap(server, key, path);
        try {
            checkStoragePath(server, path);
            checkRealPath(legacyConfig);
            if (Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)) {
                if (!Files.isRegularFile(path.resolve(Utils.WORLD_YML_NAME), LinkOption.NOFOLLOW_LINKS)
                        && !Files.isRegularFile(legacyConfig, LinkOption.NOFOLLOW_LINKS)) {
                    throw new IOException("Missing Multiworld ownership metadata: " + path);
                }
                List<Path> entries;
                try (var tree = Files.walk(path)) {
                    entries = tree.sorted(Comparator.reverseOrder()).toList();
                }
                for (Path entry : entries) {
                    if (Files.isSymbolicLink(entry) || !entry.toRealPath().equals(entry)) {
                        throw new IOException("Dimension contains redirected storage: " + entry);
                    }
                    String fileName = entry.getFileName().toString();
                    if ((fileName.equals(Utils.WORLD_YML_NAME) || fileName.equals("level.dat")) && !entry.getParent().equals(path)
                            || fileName.endsWith(".mca") && path.relativize(entry).getNameCount() > 2) {
                        throw new IOException("Dimension contains nested world data: " + entry);
                    }
                }
                unload(server, key, world);
                checkOverlap(server, key, path);
                // Never let startup discover a partly erased dimension.
                Path staging = Files.createTempDirectory(server.getWorldPath(LevelResource.ROOT), ".multiworld-delete-");
                Path detached = staging.resolve("dimension");
                Files.move(path, detached, StandardCopyOption.ATOMIC_MOVE);
                try {
                    Files.deleteIfExists(legacyConfig);
                } catch (IOException failure) {
                    Files.move(detached, path, StandardCopyOption.ATOMIC_MOVE);
                    throw failure;
                }
                unloaded.remove(key);
                try (var tree = Files.walk(staging)) {
                    entries = tree.sorted(Comparator.reverseOrder()).toList();
                }
                for (Path entry : entries) Files.delete(entry);
            } else {
                throw new IOException("Missing world directory: " + path);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Could not delete dimension " + id, e);
        }
    }

    private void checkOverlap(MinecraftServer server, ResourceKey<Level> key, Path path) {
        Set<ResourceKey<Level>> dimensions = new HashSet<>(server.levelKeys());
        dimensions.addAll(managed.keySet());
        dimensions.addAll(unloaded);
        dimensions.remove(key);
        for (ResourceKey<Level> other : dimensions) {
            Path otherPath = dimensionPath(server, other);
            if (path.startsWith(otherPath) || otherPath.startsWith(path)) {
                throw new IllegalStateException("Dimension storage overlaps " + other.identifier() + ": " + key.identifier());
            }
        }
    }

    private void unload(MinecraftServer server, ResourceKey<Level> key, MultiworldLevel world) {
        if (world == null) {
            return;
        }
        if (world.isUnloading()) {
            throw new IllegalStateException("Dimension is already unloading: " + key.identifier());
        }
        if (server.getLevel(key) != world || !world.players().isEmpty()) {
            throw new IllegalStateException("Dimension is occupied or did not close cleanly: " + key.identifier());
        }
        world.setUnloading(true);
        try {
            world.save(null, true, false);
            if (!world.players().isEmpty() || !server.levels.remove(key, world)) {
                throw new IllegalStateException("Dimension changed while saving: " + key.identifier());
            }
            world.getChunkSource().deactivateTicketsOnClosing();
            world.close();
            NeoForge.EVENT_BUS.post(new LevelEvent.Unload(world));
        } catch (IOException e) {
            throw new IllegalStateException("Could not close dimension " + key.identifier(), e);
        } finally {
            world.setUnloading(false);
            if (world.isClosed()) {
                managed.remove(key, world);
                unloaded.add(key);
            }
        }
    }

    private MultiworldLevel requireManaged(MinecraftServer server, ResourceKey<Level> key) {
        MultiworldLevel world = managed.get(key);
        ServerLevel loaded = server.getLevel(key);
        if ((world == null && !unloaded.contains(key)) || (loaded != null && loaded != world)) {
            throw new IllegalStateException("Dimension is not managed by Multiworld: " + key.identifier());
        }
        return world;
    }

    private MinecraftServer server() {
        MinecraftServer server = Objects.requireNonNull(MultiworldMod.mc, "Minecraft server is not ready");
        if (!server.isSameThread()) {
            throw new IllegalStateException("Dimensions must be managed on the server thread");
        }
        if (owner != server) {
            managed.clear();
            unloaded.clear();
            owner = server;
        }
        return server;
    }

    private static ResourceKey<Level> worldKey(String id) {
        Identifier name = Identifier.parse(id);
        CreateCommand.validateWorldId(name);
        if (!id.equals(name.toString())) {
            throw new IllegalArgumentException("Invalid dimension ID: " + id);
        }
        return ResourceKey.create(Registries.DIMENSION, name);
    }

    private static Path dimensionPath(MinecraftServer server, ResourceKey<Level> key) {
        return server.storageSource.getDimensionPath(key).toAbsolutePath().normalize();
    }

    private static void checkStoragePath(MinecraftServer server, Path path) throws IOException {
        Path root = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().resolve("dimensions");
        if (!path.startsWith(root) || root.relativize(path).getNameCount() < 2) {
            throw new IOException("Dimension path is outside its namespace: " + path);
        }
        checkRealPath(path);
        for (Path parent = path.getParent(); !parent.equals(root); parent = parent.getParent()) {
            if (Files.exists(parent.resolve(Utils.WORLD_YML_NAME), LinkOption.NOFOLLOW_LINKS)) {
                throw new IOException("Dimension is nested inside a Multiworld world: " + parent);
            }
        }
    }

    private static void checkRealPath(Path path) throws IOException {
        for (Path entry = path; entry != null; entry = entry.getParent()) {
            if (Files.isSymbolicLink(entry) || (Files.exists(entry, LinkOption.NOFOLLOW_LINKS) && !entry.toRealPath().equals(entry))) {
                throw new IOException("Redirected storage path: " + entry);
            }
        }
    }

    @Override
    public BlockPos get_pos(double x, double y, double z) {
        return BlockPos.containing(x, y, z);
    }

    @Override
    public BlockPos get_spawn(ServerLevel world) {
        return world.getRespawnData().pos();
    }

    @Override
    public boolean is_the_end(ServerLevel world) {
        return world.dimensionTypeRegistration().is(BuiltinDimensionTypes.END);
    }

    @Override
    public boolean travel(ServerPlayer player, ServerLevel world, BlockPos target) {
        var landing = SafeLanding.find(world, target);
        // Empty void worlds have no floor. Only allow staff who can actually fly.
        boolean fly = landing == null && player.mayFly() && world.isInWorldBounds(target)
                && world.getWorldBorder().isWithinBounds(target) && world.isEmptyBlock(target)
                && world.isEmptyBlock(target.above()) && world.getChunkSource().getGenerator() instanceof FlatLevelSource flat
                && flat.settings().getLayersInfo().stream().allMatch(layer -> layer.getBlockState().isAir());
        if (fly) landing = target;
        if (landing == null) {
            MultiworldMod.message(player, "No safe landing near " + target.toShortString() + " in " + world.dimension().identifier());
            return false;
        }
        var transition = new TeleportTransition(world, Vec3.atBottomCenterOf(landing), Vec3.ZERO,
                player.getYRot(), player.getXRot(), TeleportTransition.PLACE_PORTAL_TICKET);
        if (player.teleport(transition) == null) {
            MultiworldMod.message(player, "Teleport cancelled.");
            return false;
        }
        if (fly) {
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        }
        player.resetFallDistance();
        return true;
    }

    @Override
    public void teleleport(ServerPlayer player, ServerLevel world, double x, double y, double z) {
        player.teleport(new TeleportTransition(world, new Vec3(x, y, z), Vec3.ZERO, 0, 0, TeleportTransition.DO_NOTHING));
    }

    @Override
    public ChunkGenerator get_flat_chunk_gen(MinecraftServer server) {
        var biome = server.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(Biomes.PLAINS);
        var settings = new FlatLevelGeneratorSettings(Optional.of(HolderSet.direct()), biome, List.of());
        settings.setDecoration();
        return new FlatLevelSource(settings);
    }

    @Override
    public ChunkGenerator get_void_chunk_gen(MinecraftServer server) {
        var biome = server.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(Biomes.THE_VOID);
        var settings = new FlatLevelGeneratorSettings(Optional.of(HolderSet.direct()), biome, List.of());
        settings.getLayersInfo().add(new FlatLayerInfo(1, Blocks.AIR));
        settings.updateLayers();
        return new FlatLevelSource(settings);
    }

    @Override
    public boolean permissionLevel(CommandSourceStack source, int level) {
        return switch (level) {
            case 0 -> true;
            case 1 -> source.permissions().hasPermission(Permissions.COMMANDS_MODERATOR);
            case 2 -> source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
            case 3 -> source.permissions().hasPermission(Permissions.COMMANDS_ADMIN);
            case 4 -> source.permissions().hasPermission(Permissions.COMMANDS_OWNER);
            default -> false;
        };
    }

    @Override
    public boolean permissionLevel(ServerPlayer player, int level) {
        return permissionLevel(player.createCommandSourceStack(), level);
    }
}
