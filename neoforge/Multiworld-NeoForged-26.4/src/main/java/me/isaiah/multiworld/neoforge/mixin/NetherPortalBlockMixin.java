package me.isaiah.multiworld.neoforge.mixin;

import me.isaiah.multiworld.command.PortalCommand;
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
        if (!(entity instanceof ServerPlayer)) return;
        for (var portal : PortalCommand.KNOWN_PORTALS.values()) {
            if (!level.dimension().identifier().equals(portal.getOriginWorldId())) continue;
            BlockPos min = portal.getMinPos();
            BlockPos max = portal.getMaxPos();
            if (pos.getX() < min.getX() || pos.getX() > max.getX()
                    || pos.getY() < min.getY() || pos.getY() > max.getY()
                    || pos.getZ() < min.getZ() || pos.getZ() > max.getZ()) continue;
            var target = portal.getDestWorld();
            if (target == null) {
                result.setReturnValue(null);
                return;
            }
            result.setReturnValue(new TeleportTransition(target, Vec3.atBottomCenterOf(portal.getDestLocation()),
                    Vec3.ZERO, entity.getYRot(), entity.getXRot(), TeleportTransition.PLACE_PORTAL_TICKET));
            return;
        }
    }
}
