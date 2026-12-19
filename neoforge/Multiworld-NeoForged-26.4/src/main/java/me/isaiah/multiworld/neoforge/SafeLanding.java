package me.isaiah.multiworld.neoforge;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

public final class SafeLanding {
    private SafeLanding() {}

    // Bound synchronous generation to the local area. Never build or clear blocks.
    public static BlockPos find(ServerLevel world, BlockPos target) {
        if (target == null || !world.isInWorldBounds(target) || !world.getWorldBorder().isWithinBounds(target)) return null;
        for (int radius = 0; radius <= 6; radius++) {
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    if (Math.max(Math.abs(x), Math.abs(z)) != radius) continue;
                    BlockPos pos = target.offset(x, 0, z);
                    if (!world.getWorldBorder().isWithinBounds(pos)) continue;
                    // Unlike randomTeleport this also works beyond the player's view distance.
                    world.getChunkAt(pos);
                    if (safe(world, pos)) return pos;
                    for (int dy = 1; dy <= 6; dy++) {
                        if (safe(world, pos.above(dy))) return pos.above(dy);
                        if (safe(world, pos.below(dy))) return pos.below(dy);
                    }
                    // Never use a surface heightmap to land on the Nether roof.
                    if (!world.dimensionType().hasCeiling()) {
                        BlockPos surface = world.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos);
                        if (safe(world, surface)) return surface;
                    }
                }
            }
        }
        return null;
    }

    private static boolean safe(ServerLevel world, BlockPos feet) {
        if (feet.getY() <= world.getMinY() || feet.getY() >= world.getMaxY()) return false;
        var below = feet.below();
        var floor = world.getBlockState(below);
        return floor.isFaceSturdy(world, below, Direction.UP) && floor.getFluidState().isEmpty()
                && !floor.is(Blocks.MAGMA_BLOCK) && !floor.is(Blocks.CAMPFIRE)
                && !floor.is(Blocks.SOUL_CAMPFIRE) && !floor.is(Blocks.CACTUS)
                && world.isEmptyBlock(feet) && world.isEmptyBlock(feet.above());
    }
}
