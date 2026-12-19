package me.isaiah.multiworld.neoforge.mixin;

import me.isaiah.multiworld.command.PortalCommand;
import me.isaiah.multiworld.command.SpawnCommand;
import me.isaiah.multiworld.neoforge.SafeLanding;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(NetherPortalBlock.class)
abstract class NetherPortalBlockMixin {
    @Inject(method = "getPortalDestination", at = @At("HEAD"), cancellable = true)
    private void multiworld$destination(ServerLevel level, Entity entity, BlockPos pos,
                                        CallbackInfoReturnable<TeleportTransition> result) {
        if (!(entity instanceof ServerPlayer player)) return;
        for (var portal : PortalCommand.KNOWN_PORTALS.values()) {
            if (!level.dimension().identifier().equals(portal.getOriginWorldId())) continue;
            BlockPos min = portal.getMinPos();
            BlockPos max = portal.getMaxPos();
            if (pos.getX() < min.getX() || pos.getX() > max.getX()
                    || pos.getY() < min.getY() || pos.getY() > max.getY()
                    || pos.getZ() < min.getZ() || pos.getZ() > max.getZ()) continue;
            var target = portal.getDestWorld();
            // A matched custom portal must never fall through to vanilla Nether travel.
            result.setReturnValue(null);
            if (target == null) {
                player.sendSystemMessage(Component.literal("Portal destination is unavailable."));
                return;
            }
            BlockPos requested;
            try {
                requested = portal.getDestLocation();
            } catch (IllegalArgumentException | IndexOutOfBoundsException e) {
                player.sendSystemMessage(Component.literal("Invalid portal coordinates."));
                return;
            }
            BlockPos landing = SafeLanding.find(target, requested);
            if (landing == null) {
                landing = SafeLanding.find(target, SpawnCommand.getSpawn(target));
                if (landing == null) {
                    player.sendSystemMessage(Component.literal("Portal blocked: no safe exit."));
                    return;
                }
                player.sendSystemMessage(Component.literal("Unsafe portal exit. Using destination spawn."));
            }
            player.resetFallDistance();
            result.setReturnValue(new TeleportTransition(target, Vec3.atBottomCenterOf(landing),
                    Vec3.ZERO, entity.getYRot(), entity.getXRot(), TeleportTransition.PLACE_PORTAL_TICKET));
            return;
        }
    }
}
