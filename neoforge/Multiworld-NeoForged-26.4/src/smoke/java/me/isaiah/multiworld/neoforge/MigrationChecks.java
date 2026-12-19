package me.isaiah.multiworld.neoforge;

import me.isaiah.multiworld.command.CreateCommand;
import me.isaiah.multiworld.config.FileConfigurationSelfTest;
import me.isaiah.multiworld.portal.PortalUtil;
import net.minecraft.resources.Identifier;

public final class MigrationChecks {
    public static void main(String[] args) throws Exception {
        FileConfigurationSelfTest.main(args);
        System.out.println("PASS metadata creation, preservation, refused writes and seed precision");
        CreateCommand.validateWorldId(Identifier.parse("multiworld:player_test"));
        for (String name : new String[]{"minecraft:overworld", "minecraft:the_nether", "minecraft:the_end",
                "multiworld:../outside", "multiworld:/absolute", "multiworld:one//two", "multiworld:."}) {
            try {
                CreateCommand.validateWorldId(Identifier.parse(name));
                throw new AssertionError("Unsafe world ID accepted: " + name);
            } catch (IllegalArgumentException expected) {
                // The command must reject the ID before touching the filesystem.
            }
        }
        System.out.println("PASS protected dimensions and invalid storage paths");
        for (String prefix : new String[]{"e:", "w:"}) {
            String target = PortalUtil.extractIdentifier(prefix + "multiworld:player_test:1,65,-1");
            if (!target.equals("multiworld:player_test")) throw new AssertionError(target);
        }
        System.out.println("PASS coordinate portal destinations");
    }
}
