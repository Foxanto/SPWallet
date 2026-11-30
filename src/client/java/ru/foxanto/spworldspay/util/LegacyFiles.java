package ru.foxanto.spworldspay.util;

import net.fabricmc.loader.api.FabricLoader;
import ru.foxanto.spworldspay.SPWorldsPay;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.stream.Stream;

/**
 * One-time move of the files SPWallet kept under {@code config/} to the names SPWorlds Pay uses.
 *
 * <p>The mod id changed, so without this the player would appear to have lost their cards, saved
 * payments and journal. Nothing is deleted: the old files stay where they are, and a new file is
 * copied only when the new one does not exist yet.
 */
public final class LegacyFiles {
    private LegacyFiles() {}

    public static void copyFileIfMissing(Path target, String legacyName) {
        if (Files.exists(target)) {
            return;
        }

        Path source = FabricLoader.getInstance().getConfigDir().resolve(legacyName);

        if (!Files.isRegularFile(source)) {
            return;
        }

        try {
            Files.createDirectories(target.getParent());
            Files.copy(source, target, StandardCopyOption.COPY_ATTRIBUTES);
        } catch (IOException e) {
            SPWorldsPay.LOGGER.warn("Could not copy the old {} to {}", source, target, e);
        }
    }

    public static void copyDirectoryIfMissing(Path target, String legacyName) {
        if (Files.exists(target)) {
            return;
        }

        Path source = FabricLoader.getInstance().getConfigDir().resolve(legacyName);

        if (!Files.isDirectory(source)) {
            return;
        }

        try (Stream<Path> files = Files.walk(source)) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                Path copy = target.resolve(source.relativize(file).toString());
                Files.createDirectories(copy.getParent());
                Files.copy(file, copy, StandardCopyOption.COPY_ATTRIBUTES);
            }
        } catch (IOException e) {
            SPWorldsPay.LOGGER.warn("Could not copy the old {} to {}", source, target, e);
        }
    }
}
