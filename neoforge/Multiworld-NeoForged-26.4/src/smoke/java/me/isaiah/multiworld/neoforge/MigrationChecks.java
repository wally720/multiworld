package me.isaiah.multiworld.neoforge;

import java.nio.file.Files;
import java.nio.file.Path;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import net.minecraft.commands.arguments.SerializableArgument;
import net.minecraft.commands.suggestions.CustomSuggestion;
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
        if (BorderCommand.parseDiameter("3000") != 3000
                || BorderCommand.parseDiameter("1") != 1
                || BorderCommand.parseDiameter("59999968") != 59999968) throw new AssertionError("Valid border rejected");
        for (String bad : new String[]{"NaN", "Infinity", "0", "60000000", "abc"}) {
            try {
                BorderCommand.parseDiameter(bad);
                throw new AssertionError("Invalid border accepted: " + bad);
            } catch (IllegalArgumentException expected) {
                // Reject before touching a world's border.
            }
        }
        System.out.println("PASS world border diameter validation");
        var dispatcher = new CommandDispatcher<CommandSourceStack>();
        MultiworldModNeoForge.registerCommands(dispatcher);
        var message = (ArgumentCommandNode<?, ?>) dispatcher.getRoot().getChild("mw").getChild("message");
        SerializableArgument.unwrapOrThrow(message.getType());
        CustomSuggestion.unwrapOrThrow(message.getCustomSuggestions());
        System.out.println("PASS 26.4.1 serializable argument and suggestion provider");
        SpawnChecks.runIsolated();
    }
}
