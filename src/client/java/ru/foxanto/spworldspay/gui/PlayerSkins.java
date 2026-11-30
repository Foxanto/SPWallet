package ru.foxanto.spworldspay.gui;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.yggdrasil.ProfileResult;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.entity.player.PlayerSkin;
import org.jetbrains.annotations.Nullable;
import ru.foxanto.spworldspay.SPWorldsPay;
import ru.foxanto.spworldspay.util.DebugData;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Skins of other players, drawn the way the game draws players: through the real player renderer,
 * on a stand-in player that only exists to be drawn. That is what makes the Ears mod work here — it
 * hooks the player renderer, so its ears, tails, wings and snouts come along on every skin and head
 * the wallet shows. Without Ears the same code draws a plain vanilla player.
 *
 * <p>Finding a skin costs requests to Mojang, which answers 429 as soon as there are a few too
 * many. So:
 * <ul>
 *     <li>someone in the tab list costs nothing — the game has their skin already;</li>
 *     <li>the signed textures of every profile found are kept on disk for a day
 *     ({@code config/spworldspay/skins.json}); the picture itself the game's skin manager caches;</li>
 *     <li>with a UUID at hand (calls carry one) it is one request, not two;</li>
 *     <li>requests go one at a time with a pause between them, and a refusal is tried again later,
 *     waiting longer each time, instead of being remembered as "no skin" for good.</li>
 * </ul>
 * Until a skin is in, the default skin for that player stands in.
 */
public final class PlayerSkins {
    private static final long PROFILE_TTL_MS = 24 * 3600_000L;
    private static final long NOT_FOUND_RETRY_MS = 10 * 60_000L;
    private static final long FIRST_RETRY_MS = 15_000L;
    private static final long MAX_RETRY_MS = 5 * 60_000L;
    private static final long REQUEST_GAP_MS = 350L;

    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("spworldspay").resolve("skins.json");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    static {
        ru.foxanto.spworldspay.util.LegacyFiles.copyFileIfMissing(FILE, "spwallet/skins.json");
    }

    private static final Map<String, Entry> CACHE = new ConcurrentHashMap<>();
    /** What is kept on disk, by lower-cased name. */
    private static final Map<String, Stored> STORED = new ConcurrentHashMap<>();
    private static final ScheduledExecutorService WORKER = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "SPWorldsPay-Skins");
        t.setDaemon(true);
        return t;
    });
    private static volatile boolean storeLoaded;

    private PlayerSkins() {}

    /** A profile's signed textures as Mojang gave them, and when. */
    private record Stored(String uuid, String name, String value, @Nullable String signature, long at) {}

    private static final class Entry {
        final String name;
        volatile @Nullable UUID uuid;
        volatile GameProfile profile;
        volatile PlayerSkin skin;
        volatile boolean real;
        volatile boolean queued;
        volatile long retryAt;
        volatile long retryDelay = FIRST_RETRY_MS;
        @Nullable Stand stand;
        @Nullable ClientLevel standLevel;

        Entry(String name, @Nullable UUID uuid) {
            this.name = name;
            this.uuid = uuid;
            UUID id = uuid != null ? uuid : UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
            this.profile = new GameProfile(id, name);
            this.skin = DefaultPlayerSkin.get(id);
        }
    }

    /** A player that is never in the world, only drawn, wearing whatever skin was looked up. */
    private static final class Stand extends RemotePlayer {
        private final Entry entry;

        Stand(ClientLevel level, Entry entry) {
            super(level, entry.profile);
            this.entry = entry;
        }

        @Override
        public PlayerSkin getSkin() {
            return this.entry.skin;
        }

        /**
         * The stand-in is never in the world, so its synched skin customisation stays at zero and
         * the renderer hid the whole second skin layer: jacket, sleeves, pants and the hat. The
         * wallet shows the player as they are drawn in the world, so every skin part is on.
         */
        @Override
        public boolean isModelPartShown(PlayerModelPart part) {
            return part != PlayerModelPart.CAPE;
        }
    }

    /** The skin for {@code name}, the default one until the real one has come in. */
    public static PlayerSkin skin(String name) {
        return entry(name, null).skin;
    }

    /**
     * Draws the whole player standing in the box, turning to follow the mouse like the player in
     * the inventory does.
     */
    public static void drawModel(GuiGraphics graphics, String name, int x1, int y1, int x2, int y2,
                                 int scale, float mouseX, float mouseY) {
        Entry entry = entry(name, null);
        Stand stand = stand(entry);

        if (stand == null) {
            int size = Math.min(x2 - x1, y2 - y1) / 2;
            PlayerFaceRenderer.draw(graphics, entry.skin, (x1 + x2 - size) / 2, (y1 + y2 - size) / 2, size);
            return;
        }

        InventoryScreen.renderEntityInInventoryFollowsMouse(graphics, x1, y1, x2, y2, scale, 0.0625F,
                mouseX, mouseY, stand);
    }

    public static void drawHead(GuiGraphics graphics, String name, int x, int y, int size) {
        drawHead(graphics, name, null, x, y, size);
    }

    /**
     * Draws the player's head in a {@code size} square: the model again, scaled up and cut down to
     * the head, so whatever Ears puts on a head (ears, horns, a snout) shows too. With the UUID at
     * hand the skin takes one request instead of two.
     */
    public static void drawHead(GuiGraphics graphics, String name, @Nullable String uuid, int x, int y, int size) {
        Entry entry = entry(name, parseUuid(uuid));
        Stand stand = stand(entry);

        if (stand == null) {
            PlayerFaceRenderer.draw(graphics, entry.skin, x, y, size);
            return;
        }

        // The head is half a block tall, so this scale makes it about four fifths of the box; the
        // offset moves the point the renderer centres on from the middle of the body up to the
        // middle of the head.
        int pad = size / 4;
        int scale = Math.round(size * 1.85F);
        float centreX = x + size / 2F;
        float centreY = y + size / 2F;
        InventoryScreen.renderEntityInInventoryFollowsMouse(graphics, x - pad, y - pad, x + size + pad, y + size + pad,
                scale, 0.68F, centreX, centreY, stand);
    }

    private static @Nullable Stand stand(Entry entry) {
        ClientLevel level = Minecraft.getInstance().level;

        if (level == null) {
            return null;
        }

        // A new world means a new level, and the old stand-in would draw against the old one.
        if (entry.stand == null || entry.standLevel != level) {
            entry.stand = new Stand(level, entry);
            entry.standLevel = level;
        }

        return entry.stand;
    }

    private static Entry entry(String name, @Nullable UUID uuid) {
        Entry entry = CACHE.computeIfAbsent(name.toLowerCase(Locale.ROOT), key -> new Entry(name, uuid));

        if (uuid != null && entry.uuid == null) {
            entry.uuid = uuid;
        }

        if (!entry.real && !entry.queued && System.currentTimeMillis() >= entry.retryAt) {
            resolve(entry);
        }

        return entry;
    }

    /** Fills the skin in from whatever is cheapest: the tab list, the disk, and only then Mojang. */
    private static void resolve(Entry entry) {
        Minecraft client = Minecraft.getInstance();

        if (client.getConnection() != null) {
            PlayerInfo info = client.getConnection().getPlayerInfoIgnoreCase(entry.name);

            if (info != null) {
                entry.profile = info.getProfile();
                entry.skin = info.getSkin();
                entry.real = true;
                return;
            }
        }

        // While debugging nothing goes out; the local player's skin stands in for everyone.
        if (DebugData.enabled() && !DebugData.showcase()) {
            if (client.player != null) entry.skin = client.player.getSkin();
            entry.real = true;
            return;
        }

        entry.queued = true;
        WORKER.execute(() -> fetch(entry));
    }

    private static void fetch(Entry entry) {
        Minecraft client = Minecraft.getInstance();
        String key = entry.name.toLowerCase(Locale.ROOT);

        try {
            loadStore();
            Stored stored = STORED.get(key);
            GameProfile profile;

            if (stored != null && System.currentTimeMillis() - stored.at() < PROFILE_TTL_MS) {
                profile = new GameProfile(UUID.fromString(stored.uuid()), stored.name());
                profile.properties().put("textures", new Property("textures", stored.value(), stored.signature()));
            } else {
                UUID uuid = entry.uuid;

                if (uuid == null) {
                    Optional<GameProfile> found = client.services().profileResolver().fetchByName(entry.name);
                    pause();
                    if (found.isEmpty()) {
                        notFound(entry);
                        return;
                    }
                    uuid = found.get().id();
                    entry.uuid = uuid;
                }

                ProfileResult result = client.services().sessionService().fetchProfile(uuid, true);
                pause();
                if (result == null) {
                    notFound(entry);
                    return;
                }

                profile = result.profile();
                Property textures = profile.properties().get("textures").stream().findFirst().orElse(null);
                if (textures != null) {
                    STORED.put(key, new Stored(uuid.toString(), profile.name(), textures.value(), textures.signature(),
                            System.currentTimeMillis()));
                    save();
                }
            }

            GameProfile ready = profile;
            entry.profile = ready;
            client.getSkinManager().get(ready).thenAccept(skin -> {
                if (skin.isPresent()) {
                    entry.skin = skin.get();
                    entry.real = true;
                    entry.retryDelay = FIRST_RETRY_MS;
                } else {
                    retryLater(entry);
                }
                entry.queued = false;
            }).exceptionally(error -> {
                retryLater(entry);
                entry.queued = false;
                return null;
            });
        } catch (Exception error) {
            // Mostly Mojang's 429: try again later, waiting longer each time.
            SPWorldsPay.LOGGER.debug("Could not load the skin of {}: {}", entry.name, error.toString());
            retryLater(entry);
            entry.queued = false;
            pause();
        }
    }

    private static void notFound(Entry entry) {
        entry.retryAt = System.currentTimeMillis() + NOT_FOUND_RETRY_MS;
        entry.queued = false;
    }

    private static void retryLater(Entry entry) {
        entry.retryAt = System.currentTimeMillis() + entry.retryDelay;
        entry.retryDelay = Math.min(MAX_RETRY_MS, entry.retryDelay * 2);
    }

    /** Spaces the requests out, so a list of heads does not hit Mojang all at once. */
    private static void pause() {
        try {
            TimeUnit.MILLISECONDS.sleep(REQUEST_GAP_MS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static synchronized void loadStore() {
        if (storeLoaded) return;
        storeLoaded = true;
        try {
            if (Files.exists(FILE)) {
                Map<String, Stored> read = GSON.fromJson(Files.readString(FILE), new TypeToken<HashMap<String, Stored>>() {}.getType());
                if (read != null) {
                    long now = System.currentTimeMillis();
                    read.forEach((key, value) -> {
                        if (value != null && value.value() != null && now - value.at() < PROFILE_TTL_MS) STORED.put(key, value);
                    });
                }
            }
        } catch (Exception e) {
            SPWorldsPay.LOGGER.warn("Could not read {}: {}", FILE, e.toString());
        }
    }

    private static synchronized void save() {
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(new HashMap<>(STORED)));
        } catch (Exception e) {
            SPWorldsPay.LOGGER.warn("Could not write {}: {}", FILE, e.toString());
        }
    }

    private static @Nullable UUID parseUuid(@Nullable String uuid) {
        if (uuid == null || uuid.isEmpty()) return null;
        try {
            String plain = uuid.replace("-", "");
            if (plain.length() != 32) return null;
            return UUID.fromString(plain.replaceFirst("(.{8})(.{4})(.{4})(.{4})(.{12})", "$1-$2-$3-$4-$5"));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
