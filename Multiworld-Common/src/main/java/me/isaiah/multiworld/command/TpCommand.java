package me.isaiah.multiworld.command;

import java.util.HashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;

import me.isaiah.multiworld.I18n;
import me.isaiah.multiworld.MultiworldMod;
import me.isaiah.multiworld.Utils;
import me.isaiah.multiworld.config.*;

public class TpCommand implements Command {

    public static int run(MinecraftServer mc, ServerPlayer plr, String[] args) {
        HashMap<String,ServerLevel> worlds = new HashMap<>();
        mc.levelKeys().forEach(r -> {
            ServerLevel world = mc.getLevel(r);
            worlds.put(r.identifier().toString(), world);
        });
        
        String arg1 = args[1];
        if (arg1.indexOf(':') == -1) arg1 = "multiworld:" + arg1;
        
        if (null == plr) {
        	// Console
        	if (args.length <= 2) {
        		return 0;
        	}

        	String target = args[2];
        	plr = mc.getPlayerList().getPlayerByName(target);
            if (plr == null) return 0;
        }

        if (worlds.containsKey(arg1)) {
            ServerLevel w = worlds.get(arg1);
            Identifier id = w.dimension().identifier();
            BlockPos sp = SpawnConfig.resolve(id, () -> defaultDestination(w, id));
			
            if (null == sp) {
                // Send Null Spawn Message
                I18n.message(plr, I18n.NULL_SPAWN);
                sp = new BlockPos(1, 40, 1);
            }
            // plr.sendMessage(text("Teleporting...", Formatting.GOLD), false);
            
            // Send Teleporting Message
            I18n.message(plr, I18n.TELEPORTING);

            if (MultiworldMod.get_world_creator() instanceof SpawnCommand.SafeTravel travel) {
                return travel.travel(plr, w, sp) ? 1 : 0;
            }
            sp = findSafePos(w, sp);

            // TeleportTarget target = new TeleportTarget(new Vec3d(sp.getX(), sp.getY(), sp.getZ()), new Vec3d(0, 0, 0), 0f, 0f);
            // FabricDimensionInternals.changeDimension(plr, w, target);

            MultiworldMod.get_world_creator().teleleport(plr, w, sp.getX(), sp.getY(), sp.getZ());
            
            return 1;
        }
        MultiworldMod.message(plr, "Unknown world: " + arg1);
        return 0;
    }
    
    private static BlockPos defaultDestination(ServerLevel world, Identifier id) {
        boolean isEnd = Util.THE_END_ID.equals(id);
        if (!isEnd) {
            try {
                isEnd = MultiworldMod.get_world_creator().is_the_end(world);
            } catch (NoSuchMethodError | Exception ignored) {
                // Fall back to the configured environment on platforms without this hook.
            }
        }
        if (isEnd || "END".equalsIgnoreCase(read_env_from_config(id.toString(), id))) {
            method_29200_createEndSpawnPlatform(world);
            return ServerLevel.END_SPAWN_POINT;
        }
        return SpawnCommand.multiworld_method_43126(world);
    }

    /**
     * net.minecraft.class_3218.method_29200
     * 
     * TODO: check why method_29200 removed in 1.20.1
     */
    public static void method_29200_createEndSpawnPlatform(ServerLevel world) {
        BlockPos lv = ServerLevel.END_SPAWN_POINT;
        int i = lv.getX();
        int j = lv.getY() - 2;
        int k = lv.getZ();
        BlockPos.betweenClosed(i - 2, j + 1, k - 2, i + 2, j + 3, k + 2).forEach(pos -> world.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState()));
        BlockPos.betweenClosed(i - 2, j, k - 2, i + 2, j, k + 2).forEach(pos -> world.setBlockAndUpdate(pos, Blocks.OBSIDIAN.defaultBlockState()));
    }

    private static BlockPos findSafePos(ServerLevel w, BlockPos sp) {
        BlockPos pos = sp;
        while (!w.isOutsideBuildHeight(pos) && !w.getBlockState(pos).isAir()) {
            pos = pos.offset(0, 1, 0);
        }
        
        while (!w.isOutsideBuildHeight(pos.below()) && w.getBlockState(pos.below()).isAir()) {
            pos = pos.below();
        }
        return w.isOutsideBuildHeight(pos.below()) ? sp : pos;
    }
	
	// getSpawnPos
	public static BlockPos multiworld_method_43126(ServerLevel world) {
        return SpawnCommand.multiworld_method_43126(world);
    }
	
	public static String read_env_from_config(String idStr, Identifier id) {
        /*
		File config_dir = new File("config");
        config_dir.mkdirs();
		
		String[] spl = id.split(":");
        
        File cf = new File(config_dir, "multiworld"); 
        cf.mkdirs();

        File worlds = new File(cf, "worlds");
        worlds.mkdirs();

        File namespace = new File(worlds, spl[0]);
        namespace.mkdirs();

        File wc = new File(namespace, spl[1] + ".yml");
        */
        FileConfiguration config;
        try {
			config = Utils.getConfigOrNull(id);
			if (null == config) {
				return "NORMAL";
			}
			String env = config.getString("environment");
			return env;
        } catch (Exception e) {
            e.printStackTrace();
        }
		return "NORMAL";
    }

}
