package me.isaiah.multiworld.command;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import me.isaiah.multiworld.MultiworldMod;
import me.isaiah.multiworld.Utils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.gamerules.GameRule;

public final class GameruleCommand2 implements IGameruleCommand {
    private final Map<String, GameRule<?>> rules = new HashMap<>();

    public void initRulesMapIfNeeded(MinecraftServer server) {
        if (rules.isEmpty()) {
            server.overworld().getGameRules().availableRules().forEach(rule -> {
                rules.put(rule.id(), rule);
                rules.put(rule.getIdentifier().toString(), rule);
            });
        }
    }

    public Set<String> getKeys() {
        return rules.keySet();
    }

    public void set_gamerule_from_cfg(ServerLevel world, String key, String value) {
        var rule = rules.get(key.substring("gamerule_".length()));
        if (rule == null || !apply(world, rule, value)) {
            MultiworldMod.LOGGER.warn("Invalid saved rule {} in {}", key, world.dimension());
        }
    }

    private static <T> boolean apply(ServerLevel world, GameRule<T> rule, String value) {
        var parsed = rule.deserialize(value).result();
        parsed.ifPresent(v -> world.getGameRules().set(rule, v, world.getServer()));
        return parsed.isPresent();
    }

    public int run(MinecraftServer server, ServerPlayer player, String[] args) {
        initRulesMapIfNeeded(server);
        var world = player.level();
        var rule = args.length > 1 ? rules.get(args[1]) : null;
        if (rule == null || args.length > 3) {
            MultiworldMod.message(player, "Usage: /mw gamerule <rule> [value]");
            return 0;
        }
        if (args.length == 3) {
            if (!apply(world, rule, args[2])) {
                MultiworldMod.message(player, "Invalid value for " + rule.id());
                return 0;
            }
            try {
                var config = Utils.getConfigOrNull(world.dimension().identifier());
                if (config != null) {
                    config.set("gamerule_" + rule.id(), args[2]);
                    config.save();
                }
            } catch (IOException e) {
                MultiworldMod.LOGGER.error("Cannot save gamerules", e);
                MultiworldMod.message(player, "Rule changed but could not be saved.");
                return 0;
            }
        }
        MultiworldMod.message(player, rule.id() + ": " + world.getGameRules().get(rule));
        return 1;
    }
}
