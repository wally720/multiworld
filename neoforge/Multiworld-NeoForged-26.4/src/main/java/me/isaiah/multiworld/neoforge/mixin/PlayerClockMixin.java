package me.isaiah.multiworld.neoforge.mixin;

import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.clock.ServerClockManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerList.class)
abstract class PlayerClockMixin {
    // Login, respawn and dimension transfers must use the destination clock.
    @Redirect(method = "sendLevelInfo", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/MinecraftServer;clockManager()Lnet/minecraft/world/clock/ServerClockManager;"))
    private ServerClockManager multiworld$clock(MinecraftServer server, ServerPlayer player, ServerLevel level) {
        return level.clockManager();
    }

    // Vanilla broadcasts changes, including partial clock updates, to every dimension.
    @Inject(method = "broadcastAll(Lnet/minecraft/network/protocol/Packet;)V", at = @At("HEAD"), cancellable = true)
    private void multiworld$syncClocks(Packet<?> packet, CallbackInfo ci) {
        if (!(packet instanceof ClientboundSetTimePacket)) return;
        for (ServerPlayer player : ((PlayerList) (Object) this).getPlayers()) {
            player.connection.send(player.level().clockManager().createFullSyncPacket());
        }
        ci.cancel();
    }
}
