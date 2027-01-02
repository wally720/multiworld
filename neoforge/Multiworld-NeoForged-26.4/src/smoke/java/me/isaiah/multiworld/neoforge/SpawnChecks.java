package me.isaiah.multiworld.neoforge;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;
import java.util.stream.Collectors;

import me.isaiah.multiworld.command.SpawnConfigChecks;

final class SpawnChecks {
    static void runIsolated() throws Exception {
        Path temp = Files.createTempDirectory("multiworld-spawn-smoke-");
        try {
            String classpath = Arrays.stream(System.getProperty("java.class.path").split(File.pathSeparator))
                    .map(entry -> Path.of(entry).toAbsolutePath().toString())
                    .collect(Collectors.joining(File.pathSeparator));
            int result = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                    "-cp", classpath, SpawnConfigChecks.class.getName())
                    .directory(temp.toFile()).inheritIO().start().waitFor();
            if (result != 0) throw new AssertionError("Isolated spawn smoke exited with code " + result);
        } finally {
            try (var paths = Files.walk(temp)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
            }
        }
    }
}
