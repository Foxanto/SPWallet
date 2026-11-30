package ru.foxanto.spworldspay;

import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Shared constants of the mod.
 *
 * <p>This project continues SPWorlds Pay, whose original author asked not to be named. It was released under the
 * MIT license. See NOTICE.md for the original copyright notice.
 */
public final class SPWorldsPay {
    public static final String MOD_ID = "spworldspay";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private SPWorldsPay() {}

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }
}
