package me.isaiah.multiworld.neoforge;

import java.io.IOException;
import java.util.List;
import java.util.function.BooleanSupplier;
import multiworld.api.IMultiworldWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Util;
import net.minecraft.world.Difficulty;
import net.minecraft.world.clock.ServerClockManager;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.DerivedLevelData;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.level.storage.LevelStorageSource.LevelStorageAccess;

final class MultiworldLevel extends ServerLevel implements IMultiworldWorld {
    private final LevelStorageAccess storage;
    private final GameRules rules;
    private final ServerClockManager clocks;
    private final DimensionData data;
    private boolean unloading;
    private boolean closed;

    MultiworldLevel(MinecraftServer server, ResourceKey<Level> key, LevelStem stem, Difficulty difficulty) {
        this(server, key, stem, new DimensionData(server, key, difficulty));
    }

    private MultiworldLevel(MinecraftServer server, ResourceKey<Level> key, LevelStem stem, DimensionData data) {
        super(server, Util.backgroundExecutor(), server.storageSource, data, key, stem, List.of(), false);
        this.storage = server.storageSource;
        this.rules = new GameRules(server.getWorldData().enabledFeatures());
        this.data = data;
        this.clocks = getDataStorage().computeIfAbsent(ServerClockManager.TYPE);
        this.clocks.init(server);
        var generator = stem.generator();
        var randomState = getChunkSource().randomState();
        BlockPos origin = generator.getOrigin(randomState).getWorldPosition().offset(8, 0, 8);
        int spawnY = generator.getSpawnHeight(this);
        if (!dimensionType().hasCeiling()) {
            spawnY = Math.max(spawnY, generator.getFirstFreeHeight(origin.getX(), origin.getZ(),
                    Heightmap.Types.WORLD_SURFACE_WG, this, randomState));
        }
        data.setSpawn(LevelData.RespawnData.of(key, origin.atY(Math.clamp(spawnY, getMinY(), getMaxY())), 0, 0));
    }

    @Override
    public ServerClockManager clockManager() {
        // ServerLevel construction can query the clock before dimension storage is ready.
        return clocks == null ? super.clockManager() : clocks;
    }

    @Override
    public void tick(BooleanSupplier haveTime) {
        if (tickRateManager().runsNormally()) clocks.tick();
        super.tick(haveTime);
    }

    void setDifficulty(Difficulty difficulty) {
        data.difficulty = difficulty;
    }

    boolean isClosed() {
        return closed;
    }

    boolean isUnloading() {
        return unloading;
    }

    void setUnloading(boolean unloading) {
        this.unloading = unloading;
    }

    @Override
    public void close() throws IOException {
        super.close();
        closed = true;
    }

    @Override
    public GameRules getGameRules() {
        // NeoForge may consult rules during ServerLevel construction.
        return rules == null ? super.getGameRules() : rules;
    }

    @Override
    public LevelData.RespawnData getRespawnData() {
        return getLevelData().getRespawnData();
    }

    @Override
    public void setRespawnData(LevelData.RespawnData respawnData) {
        data.setSpawn(respawnData);
    }

    @Override
    public Identifier multiworld$getLevelId() {
        return dimension().identifier();
    }

    @Override
    public String multiworld$getLevelName() {
        return multiworld$getLevelId().getPath();
    }

    @Override
    public LevelStorageAccess multiworld$getLevelStorageSession() {
        return storage;
    }

    @Override
    public void multiworld$saveLevelDatFile() {
        // The storage session belongs to the main save. Multiworld settings are saved in YAML.
    }

    private static final class DimensionData extends DerivedLevelData {
        private final ResourceKey<Level> key;
        private Difficulty difficulty;
        private RespawnData respawnData;

        DimensionData(MinecraftServer server, ResourceKey<Level> key, Difficulty difficulty) {
            super(server.getWorldData(), server.getWorldData().overworldData());
            this.key = key;
            this.difficulty = difficulty;
            this.respawnData = RespawnData.of(key, BlockPos.ZERO, 0, 0);
        }

        @Override
        public String getLevelName() {
            return key.identifier().getPath();
        }

        @Override
        public Difficulty getDifficulty() {
            return difficulty;
        }

        @Override
        public RespawnData getRespawnData() {
            return respawnData;
        }

        @Override
        public void setSpawn(RespawnData respawnData) {
            this.respawnData = respawnData;
        }
    }
}
