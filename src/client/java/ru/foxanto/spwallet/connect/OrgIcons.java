package ru.foxanto.spwallet.connect;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;
import ru.foxanto.spwallet.SPWallet;
import ru.foxanto.spwallet.util.DebugData;

import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Иконки организаций с сайта SPConnect: скачиваются один раз (64×64, сайт уменьшает сам) и живут
 * как текстуры игры. Пока иконка не пришла или её нет, рисующий берёт цвет организации.
 */
public final class OrgIcons {
    private static final int SIZE = 64;
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    /** По пути иконки (в нём есть версия): готовая текстура, или null, пока грузится или не вышло. */
    private static final Map<String, Identifier> LOADED = new ConcurrentHashMap<>();
    private static final Map<String, Boolean> STARTED = new ConcurrentHashMap<>();

    private OrgIcons() {}

    /**
     * Рисует иконку {@code path} квадратом {@code size}; false, если её пока нет и рисовать надо
     * что-то вместо неё.
     */
    public static boolean draw(GuiGraphics graphics, @Nullable String path, int x, int y, int size) {
        Identifier texture = texture(path);
        if (texture == null) return false;
        graphics.blit(texture, x, y, x + size, y + size, 0F, 1F, 0F, 1F);
        return true;
    }

    public static @Nullable Identifier texture(@Nullable String path) {
        if (path == null || path.isEmpty() || DebugData.enabled()) return null;
        Identifier texture = LOADED.get(path);
        if (texture == null && STARTED.putIfAbsent(path, true) == null) load(path);
        return texture;
    }

    private static void load(String path) {
        // Иконки организаций — с нашего сайта, уменьшенные; значки зон — сразу с SPTour, они и так маленькие.
        String url = path.startsWith("https://") ? path
                : ConnectApi.base() + path + (path.contains("?") ? "&" : "?") + "size=" + SIZE;
        HttpRequest request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(15)).GET().build();
        HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofByteArray()).thenAccept(response -> {
            if (response.statusCode() != 200) return;
            Minecraft.getInstance().execute(() -> {
                try {
                    NativeImage image = NativeImage.read(new ByteArrayInputStream(response.body()));
                    Identifier id = SPWallet.id("org_icon/" + Integer.toHexString(path.hashCode()).toLowerCase(Locale.ROOT));
                    Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "SPConnect " + path, image));
                    LOADED.put(path, id);
                } catch (Exception e) {
                    SPWallet.LOGGER.debug("Не удалось прочитать иконку {}", path, e);
                }
            });
        }).exceptionally(error -> null);
    }
}
