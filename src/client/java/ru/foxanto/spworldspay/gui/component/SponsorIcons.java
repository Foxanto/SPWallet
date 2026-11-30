package ru.foxanto.spworldspay.gui.component;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;
import ru.foxanto.spworldspay.SPWorldsPay;

import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Sponsor icons from the dashboard, loaded once per URL and drawn like any other texture. */
public final class SponsorIcons {
    private static final int MAX_BYTES = 1024 * 1024;
    private static final int MAX_SIDE = 256;
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    private static final Map<String, Identifier> LOADED = new ConcurrentHashMap<>();
    private static final Map<String, Boolean> STARTED = new ConcurrentHashMap<>();

    private SponsorIcons() {}

    public static boolean draw(GuiGraphics graphics, @Nullable String url, int x, int y, int size) {
        Identifier texture = texture(url);
        if (texture == null) return false;
        graphics.blit(texture, x, y, x + size, y + size, 0F, 1F, 0F, 1F);
        return true;
    }

    public static @Nullable Identifier texture(@Nullable String url) {
        if (url == null || !url.startsWith("https://")) return null;
        Identifier texture = LOADED.get(url);

        if (texture == null && STARTED.putIfAbsent(url, true) == null) {
            load(url);
        }

        return texture;
    }

    private static void load(String url) {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(10)).GET().build();
        HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofByteArray()).thenAccept(response -> {
            if (response.statusCode() != 200 || response.body().length > MAX_BYTES) return;

            Minecraft.getInstance().execute(() -> {
                try {
                    NativeImage image = NativeImage.read(new ByteArrayInputStream(response.body()));

                    if (image.getWidth() > MAX_SIDE || image.getHeight() > MAX_SIDE) {
                        image.close();
                        return;
                    }

                    Identifier id = SPWorldsPay.id("sponsor_icon/" + Integer.toHexString(url.hashCode()).toLowerCase(Locale.ROOT));
                    Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "SPWorlds Pay sponsor", image));
                    LOADED.put(url, id);
                } catch (Exception e) {
                    SPWorldsPay.LOGGER.debug("Could not read sponsor icon {}", url, e);
                }
            });
        }).exceptionally(error -> null);
    }
}
