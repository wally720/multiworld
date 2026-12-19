package me.isaiah.multiworld.command;

import java.io.IOException;

import me.isaiah.multiworld.I18n;
import me.isaiah.multiworld.MultiworldMod;
import me.isaiah.multiworld.Utils;
import me.isaiah.multiworld.config.FileConfiguration;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;

public class DifficultyCommand implements Command {

    public static int run(MinecraftServer mc, ServerPlayer plr, String[] args) {
        ServerLevel w = Command.getWorldFor(plr);

		if (args.length < 2) {
			MultiworldMod.message(plr, I18n.CMD_DIFF_USAGE);
			return 1;
		}
		
        String a1 = args[1];
        // String a2 = args[2];
        
        if (args.length >= 3) {
            String target = args[2].contains(":") ? args[2] : "multiworld:" + args[2];
            w = null;
            for (ServerLevel level : mc.getAllLevels()) {
                if (level.dimension().identifier().toString().equals(target)) {
                    w = level;
                    break;
                }
            }
            if (w == null) {
                MultiworldMod.message(plr, "Unknown world: " + target);
                return 0;
            }
        }

		Difficulty d = Difficulty.NORMAL;

		// String to Difficulty
		if (a1.equalsIgnoreCase("EASY"))         { d = Difficulty.EASY; }
		else if (a1.equalsIgnoreCase("HARD"))    { d = Difficulty.HARD; }
		else if (a1.equalsIgnoreCase("NORMAL"))  { d = Difficulty.NORMAL; }
		else if (a1.equalsIgnoreCase("PEACEFUL")){ d = Difficulty.PEACEFUL; }
		else {
			MultiworldMod.message(plr, "Invalid difficulty: " + a1);
			return 1;
		}

        String id = w.dimension().identifier().toString();
        Difficulty previous = w.getDifficulty();
        try {
            MultiworldMod.get_world_creator().set_difficulty(id, d);
            try {
                FileConfiguration config = Utils.getConfigOrNull(w.dimension().identifier());
                if (config == null) config = Util.get_config(w);
                config.set("difficulty", a1);
                config.save();
            } catch (IOException e) {
                MultiworldMod.get_world_creator().set_difficulty(id, previous);
                throw e;
            }
        } catch (IOException | IllegalStateException | IllegalArgumentException e) {
            MultiworldMod.LOGGER.warn("Cannot change difficulty for " + id, e);
            MultiworldMod.message(plr, "Cannot change difficulty for " + id);
            return 0;
        }
        MultiworldMod.message(plr, "[&cMultiworld&r]: Difficulty of world '" + w.dimension().identifier().toString() + "' is now set to: " + a1);
        return 1;
    }

}
