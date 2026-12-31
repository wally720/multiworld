package me.isaiah.multiworld.neoforge;

import java.util.HashMap;
import java.util.Map;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import me.isaiah.multiworld.InfoSuggest;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.suggestions.ServerOnlyCustomSuggestion;
import net.minecraft.network.chat.Component;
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
                "difficulty", "time", "border", "info", "tp", "create", "portal", "portal.create",
                "portal.remove", "portal.wand"}) {
            var node = new PermissionNode<>(MultiworldMod.MOD_ID, name, PermissionTypes.BOOLEAN,
                    (target, uuid, context) -> {
                        // NeoForge wraps player queries in a ParseContext.
                        ServerPlayer player = target == null ? null : target.player();
                        return player != null && isOperator(player);
                    });
            nodes.put(node.getNodeName(), node);
        }
        var bus = NeoForge.EVENT_BUS;
        bus.addListener((PermissionGatherEvent.Nodes event) -> nodes.values().forEach(n -> event.addNodes(n)));
        bus.addListener((RegisterCommandsEvent event) -> registerCommands(event.getDispatcher()));
        bus.addListener((ServerStartingEvent event) -> {
            // Item components are not bound during mod construction.
            var wand = WandEventHandler.getItemStack();
            CustomData.update(DataComponents.CUSTOM_DATA, wand, tag -> tag.putBoolean("multiworld_wand", true));
            wand.set(DataComponents.CUSTOM_NAME, Component.literal("Multiworld Portal Wand"));
            MultiworldMod.on_server_started(event.getServer());
        });
        bus.addListener((ServerStoppedEvent event) -> {
            DeleteCommand.reset();
            WandEventHandler.clearSelections();
            PortalCommand.KNOWN_PORTALS.clear();
            MultiworldMod.mc = null;
            MultiworldMod.setICreator(new NeoForgeWorldCreator());
        });
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent event) ->
                WandEventHandler.clearSelection(event.getEntity().getUUID()));
        bus.addListener((PlayerEvent.PlayerChangedDimensionEvent event) ->
                WandEventHandler.clearSelection(event.getEntity().getUUID()));
        bus.addListener((PlayerInteractEvent.LeftClickBlock event) -> {
            if (event.getEntity() instanceof ServerPlayer player && canSelect(player)) {
                event.setCanceled(true);
                if (event.getAction() == PlayerInteractEvent.LeftClickBlock.Action.START) {
                    WandEventHandler.leftClickBlock(player, event.getLevel(), event.getPos());
                    player.sendSystemMessage(Component.literal("Portal 1: " + event.getPos().toShortString()));
                }
            }
        });
        bus.addListener((PlayerInteractEvent.RightClickBlock event) -> {
            if (event.getHand() == InteractionHand.MAIN_HAND && event.getEntity() instanceof ServerPlayer player && canSelect(player)) {
                event.setCanceled(true);
                WandEventHandler.rightClickBlock(player, event.getLevel(), event.getHitVec());
                player.sendSystemMessage(Component.literal("Portal 2: " + event.getPos().toShortString()));
            }
        });
        MultiworldMod.init();
    }

    private static boolean canSelect(ServerPlayer player) {
        var item = player.getMainHandItem();
        var marker = item.get(DataComponents.CUSTOM_DATA);
        return item.is(WandEventHandler.getItemStack().getItem()) && marker != null
                && marker.contains("multiworld_wand") && Perm.check(player, "multiworld.portal.wand");
    }

    static void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
        var suggestions = new InfoSuggest();
        ServerOnlyCustomSuggestion complete = (server, context, builder) -> {
            if (context.getSource().entity() instanceof ServerPlayer player) {
                var source = player.createCommandSourceStack();
                String input = builder.getRemaining();
                if (BorderCommand.allowed(source)) {
                    if ("border".startsWith(input.toLowerCase(java.util.Locale.ROOT))) builder.suggest("border");
                    if (input.regionMatches(true, 0, "border ", 0, 7)) {
                        String[] args = input.split("\\s+", -1);
                        var next = builder.createOffset(builder.getInput().lastIndexOf(' ') + 1);
                        String prefix = next.getRemainingLowerCase();
                        if (args.length == 2) {
                            for (String action : new String[]{"get", "set"}) {
                                if (action.startsWith(prefix)) next.suggest(action);
                            }
                        } else if ((args.length == 3 && args[1].equalsIgnoreCase("get"))
                                || (args.length == 4 && args[1].equalsIgnoreCase("set"))) {
                            server.levelKeys().forEach(key -> {
                                String id = key.identifier().toString();
                                String name = id.startsWith("multiworld:") ? id.substring(11) : id;
                                if (name.startsWith(prefix)) next.suggest(name);
                                if (!id.equals(name) && !prefix.isEmpty() && id.startsWith(prefix)) next.suggest(id);
                            });
                        }
                        return next.buildFuture();
                    }
                }
                if (MultiworldMod.canUseCommands(source)) return suggestions.suggest(source, builder);
            }
            return builder.buildFuture();
        };
        dispatcher.register(Commands.literal(MultiworldMod.CMD)
                .executes(ctx -> execute(ctx.getSource(), null))
                .then(Commands.argument("message", StringArgument.greedyString())
                        .suggests(complete.toBrigadier())
                        .executes(ctx -> execute(ctx.getSource(), StringArgument.getString(ctx, "message")))));
    }

    private static int execute(CommandSourceStack source, String message) throws CommandSyntaxException {
        if (message != null) {
            String[] args = message.strip().split("\\s+");
            if (args[0].equalsIgnoreCase("border")) {
                if (BorderCommand.allowed(source)) return BorderCommand.run(source, args);
                source.sendFailure(Component.literal("Missing permission: " + BorderCommand.PERMISSION));
                return 0;
            }
        }
        // Serializable permission predicates only see vanilla permissions, not the NeoForge player.
        if (!MultiworldMod.canUseCommands(source)) {
            source.sendFailure(Component.literal("No permission to use Multiworld."));
            return 0;
        }
        int result = MultiworldMod.broadcast(source, ChatFormatting.AQUA, message);
        if ("help".equalsIgnoreCase(message) && BorderCommand.allowed(source)) {
            source.sendSuccess(() -> Component.literal(BorderCommand.USAGE), false);
        }
        return result;
    }

    private static boolean isOperator(ServerPlayer player) {
        return player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }

    @Override
    protected boolean vanillaFallback(ServerPlayer player) {
        // Operators are already the default resolver for registered nodes.
        // Never override an explicit provider denial with a second vanilla check.
        return false;
    }

    @Override
    public boolean has_impl(ServerPlayer player, String permission) {
        var node = nodes.get(permission);
        if (node == null) return false;
        if (PermissionAPI.getActivePermissionHandler() == null || !PermissionAPI.getRegisteredNodes().contains(node)) {
            return isOperator(player);
        }
        return PermissionAPI.getPermission(player, node);
    }
}
