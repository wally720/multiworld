package me.isaiah.multiworld.command;

import me.isaiah.multiworld.MultiworldMod;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;

public final class DeleteCommand {
    private static String pending;
    private static long requestedAt;

    public static void reset() {
        pending = null;
    }

    public static int run(MinecraftServer server, CommandSourceStack source, String[] args) {
        if (source.source != server || source.getEntity() != null || args.length != 2) {
            MultiworldMod.LOGGER.warn("Usage from the server console: mw delete <id>");
            return 0;
        }
        String id = args[1].contains(":") ? args[1] : "multiworld:" + args[1];
        try {
            CreateCommand.validateWorldId(MultiworldMod.new_id(id));
            long now = System.nanoTime();
            if (!id.equals(pending) || now - requestedAt > 20_000_000_000L) {
                pending = id;
                requestedAt = now;
                MultiworldMod.LOGGER.warn("Repeat mw delete {} within 20 seconds to permanently delete this world.", id);
                return 1;
            }
            reset();
            MultiworldMod.get_world_creator().delete_world(id);
            MultiworldMod.LOGGER.info("Deleted world {}", id);
            return 1;
        } catch (IllegalArgumentException | IllegalStateException e) {
            MultiworldMod.LOGGER.error("Cannot delete " + id, e);
            return 0;
        }
    }
}
