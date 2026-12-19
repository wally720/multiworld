package me.isaiah.multiworld.neoforge;

import java.util.Locale;
import me.isaiah.multiworld.perm.Perm;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;

final class BorderCommand {
    static final String PERMISSION = "multiworld.border";
    static final String USAGE = "Usage: /mw border get [world] | /mw border set <diameter> [world]";
    private static final double MAX_DIAMETER = 59_999_968;

    private BorderCommand() {}

    static boolean allowed(CommandSourceStack source) {
        var player = source.getPlayer();
        return player != null ? Perm.check(player, PERMISSION) : Perm.permissionLevel(source, 2);
    }

    static int run(CommandSourceStack source, String[] args) {
        boolean get = args.length >= 2 && args[1].equalsIgnoreCase("get");
        boolean set = args.length >= 3 && args[1].equalsIgnoreCase("set");
        int targetIndex = get ? 2 : 3;
        if ((!get && !set) || args.length > targetIndex + 1) return fail(source, USAGE);
        ServerLevel level = source.getLevel();
        if (args.length > targetIndex) {
            String target = args[targetIndex];
            Identifier id = Identifier.tryParse(target.contains(":") ? target : "multiworld:" + target);
            level = null;
            for (ServerLevel candidate : source.getServer().getAllLevels()) {
                if (candidate.dimension().identifier().equals(id)) {
                    level = candidate;
                    break;
                }
            }
            if (level == null) return fail(source, "Unknown world: " + target);
        }
        var border = level.getWorldBorder();
        if (set) {
            try {
                border.setSize(parseDiameter(args[2]));
            } catch (IllegalArgumentException e) {
                return fail(source, e.getMessage());
            }
        }
        String message = String.format(Locale.ROOT, "Border diameter for %s: %s blocks.",
                level.dimension().identifier(), java.math.BigDecimal.valueOf(border.getSize()).stripTrailingZeros().toPlainString());
        source.sendSuccess(() -> Component.literal(message), false);
        return 1;
    }

    static double parseDiameter(String value) {
        double diameter;
        try {
            diameter = Double.parseDouble(value);
        } catch (NumberFormatException e) {
            diameter = Double.NaN;
        }
        if (!Double.isFinite(diameter) || diameter < 1 || diameter > MAX_DIAMETER) {
            throw new IllegalArgumentException("Border diameter must be between 1 and 59999968 blocks.");
        }
        return diameter;
    }

    private static int fail(CommandSourceStack source, String message) {
        source.sendFailure(Component.literal(message));
        return 0;
    }
}
