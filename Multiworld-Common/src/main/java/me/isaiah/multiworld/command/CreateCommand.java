package me.isaiah.multiworld.command;

import static me.isaiah.multiworld.MultiworldMod.message;

import java.io.File;
import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Optional;
import java.util.Random;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import me.isaiah.multiworld.I18n;
import me.isaiah.multiworld.MultiworldMod;
import me.isaiah.multiworld.Utils;
import me.isaiah.multiworld.config.FileConfiguration;
import multiworld.api.WorldFolderMode;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.chunk.ChunkGenerator;

/**
 * The "/mw create" Command
 */
public class CreateCommand implements Command {
	
	public static final Logger LOGGER = LoggerFactory.getLogger("multiworld");
	
	public static HashMap<String, ChunkGenerator> customs= new HashMap<>();
	
	// TODO: expose API
	public static void registerCustomGenerator(Identifier id, ChunkGenerator gen) {
		customs.put(id.toString().toLowerCase(Locale.ROOT), gen);
	}
	
	/*
	 * Implementation of a Tuple
	 */
	static class Tuple<K, V> {
		private K first;
		private V second;

		public Tuple(K first, V second){        
			this.first = first;        
			this.second = second;    
		}
	}

	/**
	 * Parse ChunkGenerator from Arguments
	 * Ex. ("-g=FLAT") = Tuple: FlatChunkGenerator, "FLAT"
	 * 
	 * @param mc - MinecraftServer
	 * @param arg - The argument from the command
	 * @return Tuple of ChunkGenerator & Generator Name
	 */
	private static Tuple<ChunkGenerator, String> checkArgForGen(MinecraftServer mc, String arg) {
    	if (arg.startsWith("-g ") || arg.startsWith("-g=")) {
    		String ab = arg.substring("-g=".length());

    		ChunkGenerator gen1 = get_chunk_gen(mc, ab);
    		if (null != gen1) {
    			return new Tuple<>(gen1, ab);
    		} else {
    			return new Tuple<>(null, ab);
    		}
    	}
    	return null;
	}

	/**
	 * Parse World Seed from Arguments.
	 * Ex. ("-s=1345")
	 */
	private static Optional<Long> checkArgForSeed(MinecraftServer mc, String arg) {
		if (arg.startsWith("-s ") || arg.startsWith("-s=")) {
			String ab = arg.substring("-s=".length());
			if (ab.startsWith("RANDOM")) {
				return Optional.empty();
			}
			try {
				Long f = Long.parseLong(ab);
				return Optional.of(f);
			} catch (NumberFormatException e) {
				Long seed = Long.valueOf(ab.hashCode());
				return Optional.of(seed);
			}
		}
		return Optional.empty();
	}
	
	/**
	 * Parse WorldFolderMode from Arguments
	 * 
	 * @param mc - MinecraftServer
	 * @param arg - The argument from the command
	 */
	private static WorldFolderMode checkArgForMode(MinecraftServer mc, String arg) {
    	if (arg.startsWith("-m ") || arg.startsWith("-m=")) {
    		String ab = arg.substring("-m=".length());

    		try {
    			return WorldFolderMode.valueOf(ab.toUpperCase(Util.AMERICAN_STANDARD));
    		} catch (Exception ex) {
    			return WorldFolderMode.VANILLA;
    		}
    	}
    	return null;
	}

	/**
	 * Run Command
	 */
    public static int run(MinecraftServer mc, ServerPlayer plr, String[] args) {
        if (args.length == 1 || args.length == 2) {
            // Command Usage Message
            I18n.message(plr, I18n.USAGE_CREATE);
            return 0;
        }

        Random r = new Random();
        long seed = r.nextInt();

        String env = args[2];
        ChunkGenerator gen = get_chunk_gen(mc, env);
        Identifier dim = get_dim_id(env);

        if (null == dim) {
        	System.out.println("Null dimenstion ");
        	dim = Util.OVERWORLD_ID;
        }

        String arg1 = args[1];
        if (arg1.indexOf(':') == -1) {
        	arg1 = "multiworld:" + arg1;
        }

        String customGen = "";
        
        // WorldFolderMode dirMode = WorldFolderMode.BUKKIT;

        WorldFolderMode dirMode = WorldFolderMode.VANILLA;
        
        if (args.length > 3) {
        	for (int i = 3; i < args.length; i++) {
        		String arg = args[i];
	        	
	        	// Check if arg is "-g=GENERATOR"
	        	Tuple<ChunkGenerator, String> resultA = checkArgForGen(mc, arg);
	        	if (null != resultA) {
	        		if (null != resultA.first) {
	        			gen = resultA.first;
	        			customGen = resultA.second;
	        			message(plr, "Using ChunkGenerator: \"" + customGen + "\".");
	        		} else {
	        			message(plr, "&4Invalid ChunkGenerator: \"" + resultA.second + "\"");
	        		}
	        	}

	        	// Check if arg is "-s=SEED"
	        	Optional<Long> resultB = checkArgForSeed(mc, arg); 
	        	if (resultB.isPresent()) {
	        		message(plr, "Using seed \"" + resultB.get() + "\".");
	        		seed = resultB.get();
	        	}
	        	
	        	WorldFolderMode m = checkArgForMode(mc, arg);
	        	if (null != m) {
	        		dirMode = m;
	        	}
        	}
        	
        }
        
        if (gen == null) {
            message(plr, "Invalid world generator: " + env);
            return 0;
        }
        ServerLevel world;
        try {
            world = MultiworldMod.createConfigAndWorld(arg1, args[2], dim, gen, MultiworldMod.get_world_creator().newWorldDifficulty(), seed, customGen, dirMode);
        } catch (IllegalArgumentException | IllegalStateException e) {
            LOGGER.warn("Cannot create world " + arg1, e);
            message(plr, "&4Cannot create world: " + e.getMessage());
            return 0;
        }
        
        // make_config(MultiworldMod.new_id(arg1), args[2], seed, customGen);
        // ServerWorld world = MultiworldMod.create_world(arg1, dim, gen, Difficulty.NORMAL, seed);
		// make_config(world, args[2], seed, customGen);

		message(plr, I18n.CREATED_WORLD + args[1] + " (" + world.dimension().identifier() + ")");
        
        return 1;
    }

    /**
     * Return a {@link Identifier} representing the given vanilla environment,
     * or NULL if the passed argument is not NORMAL / NETHER / END.
     */
    public static Identifier get_dim_id(String env) {
    	if (env.contains("NORMAL")) {
			return Util.OVERWORLD_ID;
		}

		if (env.contains("NETHER")) {
			return Util.THE_NETHER_ID;
		}

		if (env.contains("END")) {
			return Util.THE_END_ID;
		}
		
		if (customs.containsKey(env)) {
			return MultiworldMod.new_id( env );
		}

		if (customs.containsKey( env.toLowerCase(Util.AMERICAN_STANDARD) )) {
			return MultiworldMod.new_id( env );
		}
		
		if (customs.containsKey( env.toUpperCase(Util.AMERICAN_STANDARD) )) {
			return MultiworldMod.new_id( env );
		}

		return null;
    }

    /**
     * Return a {@link ChunkGenerator} for the given vanilla environment,
     * or NULL if the passed argument is not NORMAL / NETHER / END.
     */
    public static ChunkGenerator get_chunk_gen(MinecraftServer mc, String env) {
		ChunkGenerator gen = MultiworldMod.get_world_creator().get_chunk_gen(mc, env.toUpperCase(Locale.ROOT));

		if (customs.containsKey(env)) {
			return customs.get(env);
		}
		
		if (customs.containsKey( env.toLowerCase(Util.AMERICAN_STANDARD) )) {
			return customs.get( env.toLowerCase(Util.AMERICAN_STANDARD) );
		}
		
		if (customs.containsKey( env.toUpperCase(Util.AMERICAN_STANDARD) )) {
			return customs.get( env.toUpperCase(Util.AMERICAN_STANDARD) );
		}
		return gen;
    } 
	
    /**
     * Check if World (by ID) exists.
     * 
     * @param id - World Identifier
     */
    public static boolean checkIfWorldExists(String id) {
    	Path path = Utils.getWorldDirectory(MultiworldMod.new_id(id));
		
		if (!path.toFile().isDirectory()) {
			if (MultiworldMod.mc.isDedicatedServer()) {
				MultiworldMod.LOGGER.info("Error loading World \"" + id + "\" could not find world folder: " + path);
			}
			// Singleplayer
			return false;
		}
    	return true;
    }
    
    /**
     * Load an existing saved World from config (YAML) 
     */
	public static void reinit_world_from_config(MinecraftServer mc, String id) {
        try {
			Identifier worldId = MultiworldMod.new_id(id);
			validateWorldId(worldId);
			Path legacy = legacyConfigPath(worldId);
			checkContainedPath(Utils.getWorldStoragePath().toAbsolutePath().normalize(),
					Utils.getWorldDirectory(worldId).toAbsolutePath().normalize());
			if (!Files.isRegularFile(legacy, LinkOption.NOFOLLOW_LINKS) || !checkIfWorldExists(id)) {
				return;
			}
			if (Files.exists(Utils.getWorldDirectory(worldId).resolve(Utils.WORLD_YML_NAME), LinkOption.NOFOLLOW_LINKS)) {
				LOGGER.warn("Ignoring legacy config in favor of dimension metadata for {}", id);
				return;
			}
			FileConfiguration config = new FileConfiguration(legacy.toFile());

			if (config.hasUnsupportedSyntax() || !(config.getObject("environment") instanceof String)
					|| config.getString("environment").trim().isEmpty()) {
				LOGGER.warn("Skipping incomplete legacy world config: " + legacy);
				return;
			}

			String env = config.getString("environment");

			long seed;
			if (config.is_set("seed")) {
				Object savedSeed = config.getObject("seed");
				if (!(savedSeed instanceof Integer) && !(savedSeed instanceof Long)) {
					LOGGER.warn("Skipping legacy world {} with an invalid seed", id);
					return;
				}
				seed = config.getLong("seed");
			} else {
				LOGGER.warn("Skipping legacy world {} without a seed", id);
				return;
			}

			ChunkGenerator gen = get_chunk_gen(mc, env);
		    Identifier dim = get_dim_id(env);
		    if (dim == null && gen == null) {
				LOGGER.warn("Skipping legacy world {} with an unknown environment: {}", id, env);
				return;
		    }
		    
		    if (null == dim) {
		    	dim = Util.OVERWORLD_ID;
		    }
			
			Difficulty d = Difficulty.NORMAL;

			// Set saved Difficulty
			if (config.is_set("difficulty")) {
				String di = config.getString("difficulty");

				// String to Difficulty
				if (di.equalsIgnoreCase("EASY"))     { d = Difficulty.EASY; }
				if (di.equalsIgnoreCase("HARD"))     { d = Difficulty.HARD; }
				if (di.equalsIgnoreCase("NORMAL"))   { d = Difficulty.NORMAL; }
				if (di.equalsIgnoreCase("PEACEFUL")) { d = Difficulty.PEACEFUL; }
			}

			// Gen
			if (config.is_set("custom_generator")) {
				String cg = config.getString("custom_generator");
				
				ChunkGenerator gen1 = get_chunk_gen(mc, cg);
        		if (null != gen1) {
        			gen = gen1;
        		} else {
                    LOGGER.warn("Skipping {}: unknown generator {}", id, cg);
                    return;
        		}
			}

			ServerLevel world = MultiworldMod.create_world(id, dim, gen, d, seed);

			MultiworldMod.get_world_creator().set_difficulty(id, d);

			reinitWorldGamerules(config, world);
			
        } catch (Exception e) {
            LOGGER.warn("Could not load legacy world " + id, e);
        }
	}
	
	public static void reinitWorldGamerules(FileConfiguration config, ServerLevel world) {
		IGameruleCommand gameruleCommand = Util.getGameruleCommand();
		
		if (null == gameruleCommand) {
			// Our custom Gamerule command doesn't exist
			// 1.21.11+
			return;
		}

		Util.getGameruleCommand().initRulesMapIfNeeded(MultiworldMod.mc);

		// Set Gamerules
		for (String name : gameruleCommand.getKeys()) {
			String key = "gamerule_" + name;
			
			if (config.is_set(key)) {
				
				Object o = config.getObject(key);
				
				// BoleanRule
				if (o instanceof Boolean) {
					o = ((Boolean) o) ? "true" : "false";
				}
				
				// IntRule
				if (o instanceof Integer) {
					o = String.valueOf((Integer) o);
				}
				
				if (o instanceof String) {
					gameruleCommand.set_gamerule_from_cfg(world, key, (String) o);
				}
			}
		}
	}
	
	/**
	 * Saves the World Info to a YAML Config File, to be loaded by
	 * {@link Utils#loadSavedMultiworldWorld(MinecraftServer, Path, Optional)}
	 * on next server start.
	 */
	public static void makeConfigFile(Identifier id, String dim, long seed, String cgen, WorldFolderMode dirMode, Difficulty difficulty) {
        validateWorldId(id);
        try {
			Path directory = Utils.getWorldDirectory(id, dirMode).toAbsolutePath().normalize();
			Path metadata = directory.resolve(Utils.WORLD_YML_NAME);
			checkContainedPath(Utils.getWorldStoragePath().toAbsolutePath().normalize(), metadata);
			for (var key : MultiworldMod.mc.levelKeys()) {
				if (key.identifier().equals(id)) {
					throw new FileAlreadyExistsException(id.toString());
				}
			}
			if (!Files.notExists(legacyConfigPath(id), LinkOption.NOFOLLOW_LINKS)
					|| !Files.notExists(metadata, LinkOption.NOFOLLOW_LINKS)) {
				throw new FileAlreadyExistsException(id.toString());
			}
			if (!Files.notExists(directory, LinkOption.NOFOLLOW_LINKS)) {
				try (var entries = Files.list(directory)) {
					if (entries.findAny().isPresent()) {
						throw new FileAlreadyExistsException(id.toString());
					}
				}
			}
			Files.createDirectories(directory);
			FileConfiguration config = new FileConfiguration(metadata.toFile());
			config.set("namespace", id.getNamespace());
			config.set("path", id.getPath());
			config.set("environment", dim);
			config.set("seed", seed);
			config.set("difficulty", difficulty.name());
			if (null != cgen && cgen.length() > 0) {
				config.set("custom_generator", cgen);
			}
			
			config.set("worldFolderSaveMode", dirMode);
			
			// New World Saver
			config.set("isMultiworldWorld", true);
			
			config.saveNew();
        } catch (FileAlreadyExistsException e) {
            throw new IllegalArgumentException("World or world metadata already exists: " + id, e);
        } catch (IOException | UnsupportedOperationException e) {
            throw new IllegalStateException("Could not save metadata for " + id, e);
        }
    }

	public static void validateWorldId(Identifier id) {
		if (id == null || id.equals(Util.OVERWORLD_ID) || id.equals(Util.THE_NETHER_ID) || id.equals(Util.THE_END_ID)) {
			throw new IllegalArgumentException("Invalid world identifier");
		}
		for (String segment : (id.getNamespace() + "/" + id.getPath()).split("/", -1)) {
			if (segment.isEmpty() || segment.equals(".") || segment.equals("..")
					|| (File.separatorChar == '\\' && (segment.endsWith(".")
					|| segment.matches("(con|prn|aux|nul|com[0-9]|lpt[0-9])(\\..*)?")))) {
				throw new IllegalArgumentException("Invalid world path: " + id);
			}
		}
	}

	private static Path legacyConfigPath(Identifier id) throws IOException {
		Path config = new File("config").toPath().toAbsolutePath();
		Path legacy = config.resolve("multiworld").resolve("worlds")
				.resolve(id.getNamespace()).resolve(id.getPath() + ".yml");
		checkContainedPath(config, legacy);
		return legacy;
	}

	private static void checkContainedPath(Path root, Path path) throws IOException {
		if (!path.startsWith(root) || !path.equals(path.normalize()) || path.equals(root)) {
			throw new IOException("Invalid metadata path: " + path);
		}
		for (Path current = path; ; current = current.getParent()) {
			if (Files.isSymbolicLink(current)) {
				throw new IOException("Symbolic link in world path: " + current);
			}
			if (current.equals(root)) {
				return;
			}
		}
	}

}
