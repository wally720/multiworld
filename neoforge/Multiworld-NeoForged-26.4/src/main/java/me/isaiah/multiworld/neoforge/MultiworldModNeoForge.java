package me.isaiah.multiworld.neoforge;

import java.util.HashMap;
import java.util.Map;
import me.isaiah.multiworld.MultiworldMod;
import me.isaiah.multiworld.command.DeleteCommand;
import me.isaiah.multiworld.command.PortalCommand;
import me.isaiah.multiworld.perm.Perm;
import me.isaiah.multiworld.portal.WandEventHandler;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.server.permission.PermissionAPI;
import net.neoforged.neoforge.server.permission.events.PermissionGatherEvent;
import net.neoforged.neoforge.server.permission.nodes.PermissionNode;
import net.neoforged.neoforge.server.permission.nodes.PermissionTypes;

@Mod(MultiworldMod.MOD_ID)
public final class MultiworldModNeoForge extends Perm {
    private final Map<String, PermissionNode<Boolean>> nodes = new HashMap<>();

    public MultiworldModNeoForge(ModContainer container) {
        MultiworldMod.VERSION = container.getModInfo().getVersion().toString();
        MultiworldMod.setICreator(new NeoForgeWorldCreator());
        Perm.setPerm(this);
        for (String name : new String[]{"cmd", "admin", "setspawn", "spawn", "gamerule",
                "difficulty", "time", "info", "tp", "create", "portal", "portal.create",
                "portal.remove", "portal.wand"}) {
            var node = new PermissionNode<>(MultiworldMod.MOD_ID, name, PermissionTypes.BOOLEAN,
                    (player, uuid, context) -> player != null && isOperator(player));
            nodes.put(node.getNodeName(), node);
        }
        var bus = NeoForge.EVENT_BUS;
        bus.addListener((PermissionGatherEvent.Nodes event) -> nodes.values().forEach(n -> event.addNodes(n)));
        bus.addListener((RegisterCommandsEvent event) -> MultiworldMod.register_commands(event.getDispatcher()));
        bus.addListener((ServerStartingEvent event) -> MultiworldMod.on_server_started(event.getServer()));
        bus.addListener((ServerStoppedEvent event) -> {
            DeleteCommand.reset();
            WandEventHandler.clearSelections();
            PortalCommand.KNOWN_PORTALS.clear();
            MultiworldMod.mc = null;
            MultiworldMod.setICreator(new NeoForgeWorldCreator());
        });
        bus.addListener((PlayerInteractEvent.LeftClickBlock event) ->
                WandEventHandler.leftClickBlock(event.getEntity(), event.getLevel(), event.getPos()));
        bus.addListener((PlayerInteractEvent.RightClickBlock event) ->
                WandEventHandler.rightClickBlock(event.getEntity(), event.getLevel(), event.getHitVec()));
        MultiworldMod.init();
    }

    private static boolean isOperator(ServerPlayer player) {
        return player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }

    @Override
    public boolean has_impl(ServerPlayer player, String permission) {
        var node = nodes.get(permission);
        return isOperator(player) || (node != null && PermissionAPI.getActivePermissionHandler() != null
                && PermissionAPI.getRegisteredNodes().contains(node) && PermissionAPI.getPermission(player, node));
    }
}
