package ru.foxanto.spworldspay.sponsor;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import org.jetbrains.annotations.Nullable;
import ru.foxanto.spworldspay.SPWorldsPay;
import ru.foxanto.spworldspay.config.SPWorldsPayConfig;
import ru.foxanto.spworldspay.util.SPServer;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * The sponsor list the dashboard publishes. It is public and read-only: the mod never sends the
 * player's cards, token or identity here.
 *
 * <p>The list is kept for five minutes, so opening the settings several times costs one request.
 * If the dashboard is down, the last list (or an empty one) is shown instead of blocking the screen.
 */
public final class Sponsors {
    private static final long TTL_MS = 5 * 60_000;
    private static final Gson GSON = new Gson();
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(8))
            .build();

    private static String loadedServer = "";
    private static List<Sponsor> cached = List.of();
    private static long loadedAt;
    private static @Nullable CompletableFuture<Void> loading;
    private static boolean warned;

    private Sponsors() {}

    /** One sponsor as the dashboard sends it. */
    public record Sponsor(String id, String name, @Nullable String description, String color,
                          boolean pinned, @Nullable String iconUrl, String clickUrl,
                          @Nullable Boolean showIcon, @Nullable Boolean glow, @Nullable String labelMode) {
        /** Glow is on by default, also for lists cached before the dashboard had the field. */
        public boolean glowOn() {
            return this.glow == null || this.glow;
        }

        /** The icon is shown by default, also for lists cached before the dashboard had the field. */
        public boolean showIconOn() {
            return this.showIcon == null || this.showIcon;
        }

        /** Whether the pinned line is just the name instead of «при поддержке …». */
        public boolean labelOnly() {
            return "NAME".equalsIgnoreCase(this.labelMode);
        }
    }

    /** The list already fetched for the current server, possibly empty. Never null. */
    public static List<Sponsor> cached() {
        SPServer server = server();

        if (server == null || !server.name().equals(loadedServer)) {
            return List.of();
        }

        return cached;
    }

    /** The sponsor pinned in the settings header, or null when none is pinned. */
    public static @Nullable Sponsor pinned() {
        for (Sponsor sponsor : cached()) {
            if (sponsor.pinned()) {
                return sponsor;
            }
        }

        return null;
    }

    /**
     * Asks for a fresh list if the cached one is old. {@code whenDone} runs on the client thread
     * after a network answer, so the settings screen can rebuild itself with the new entries.
     */
    public static void refresh(Runnable whenDone) {
        SPServer server = server();

        if (server == null) {
            return;
        }

        long now = System.currentTimeMillis();

        if (server.name().equals(loadedServer) && now - loadedAt < TTL_MS) {
            return;
        }

        if (loading != null) {
            loading.thenRun(() -> Minecraft.getInstance().execute(whenDone));
            return;
        }

        String key = server.name();
        loading = CompletableFuture.runAsync(() -> fetch(key))
                .whenComplete((ignored, error) -> {
                    loading = null;

                    if (error != null) {
                        if (!warned) {
                            warned = true;
                            SPWorldsPay.LOGGER.warn("Could not read sponsors: {}", error.toString());
                        }
                        return;
                    }

                    Minecraft.getInstance().execute(whenDone);
                });
    }

    private static void fetch(String server) {
        String url = SPWorldsPayConfig.get().sponsorApiUrl.strip();
        url = url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
        url += "?server=" + URLEncoder.encode(server, StandardCharsets.UTF_8);

        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(10))
                    .header("User-Agent", "SPWorldsPay/" + FabricLoader.getInstance().getModContainer("spworldspay")
                            .map(mod -> mod.getMetadata().getVersion().getFriendlyString()).orElse("dev"))
                    .GET()
                    .build();
            HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() != 200) {
                throw new IllegalStateException("HTTP " + response.statusCode());
            }

            JsonObject json = JsonParser.parseString(response.body()).getAsJsonObject();
            JsonElement array = json.get("sponsors");

            if (array == null || !array.isJsonArray()) {
                throw new IllegalStateException("no sponsors array");
            }

            List<Sponsor> list = new ArrayList<>();
            for (JsonElement element : array.getAsJsonArray()) {
                Sponsor sponsor = GSON.fromJson(element, Sponsor.class);

                if (sponsor != null && sponsor.id() != null && sponsor.name() != null && sponsor.clickUrl() != null) {
                    list.add(sponsor);
                }
            }

            cached = List.copyOf(list);
            loadedServer = server;
            loadedAt = System.currentTimeMillis();
        } catch (Exception e) {
            // Keep the old list for the rest of the TTL instead of retrying on every settings build.
            if (!server.equals(loadedServer)) {
                cached = List.of();
                loadedServer = server;
            }
            loadedAt = System.currentTimeMillis();
            throw new IllegalStateException(e);
        }
    }

    private static @Nullable SPServer server() {
        SPServer server = SPServer.current();
        return server == SPServer.OTHER ? null : server;
    }
}
