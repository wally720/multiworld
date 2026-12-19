package me.isaiah.multiworld.neoforge;

import java.nio.file.Files;
import java.nio.file.Path;
import me.isaiah.multiworld.I18n;
import me.isaiah.multiworld.MultiworldMod;
import me.isaiah.multiworld.command.CreateCommand;
import me.isaiah.multiworld.config.FileConfigurationSelfTest;
import me.isaiah.multiworld.portal.PortalUtil;
import net.minecraft.resources.Identifier;

public final class MigrationChecks {
    public static void main(String[] args) throws Exception {
        FileConfigurationSelfTest.main(args);
        System.out.println("PASS metadata creation, preservation, refused writes and seed precision");
        Path messages = Path.of("config/multiworld/i18n.yml");
        if (!Path.of("").toAbsolutePath().getFileName().toString().equals("build")) {
            throw new IllegalStateException("Run via the smokeTest task in the build directory");
        }
        Files.createDirectories(messages.getParent());
        String custom = "messages:\n    teleport: Travel now\n";
        Files.writeString(messages, custom);
        MultiworldMod.init();
        if (!custom.equals(Files.readString(messages)) || !"Travel now".equals(I18n.TELEPORTING)) {
            throw new AssertionError("Startup overwrote custom messages");
        }
        System.out.println("PASS custom translations survive initialization");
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
