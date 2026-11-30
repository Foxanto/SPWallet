package ru.foxanto.spworldspay.gui;

import io.wispforest.owo.ui.core.Surface;
import net.minecraft.client.gui.GuiGraphics;
import org.jetbrains.annotations.Nullable;
import ru.foxanto.spworldspay.api.ApiStatus;
import ru.foxanto.spworldspay.config.SPWorldsPayConfig;
import ru.foxanto.spworldspay.config.Theme;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * The Essential-styled palette SPWorlds Pay used, kept as ARGB, with a dark, a light and a gradient
 * variant.
 *
 * <p>The original stored the text colours with a zero alpha channel and relied on the font renderer
 * filling it in; that fallback is gone, so they are fully opaque here.
 *
 * <p>Every colour is read through a method rather than a constant, because the theme can be changed
 * while the game runs: anything drawn each frame follows along at once, and the few components that
 * take their colour when they are built follow when their screen is opened again.
 *
 * <p>In the gradient theme the panels are painted with the player's own colours, top to bottom, and
 * the text is whatever colour they picked. Everything else — borders, hovers, buttons — follows a
 * light or a dark chrome picked from how light that text is, so a dark text never lands on dark
 * chrome.
 *
 * <p>The light values are the counterparts of the greys in
 * {@code tools/light_theme_textures.py}, which builds the light textures out of the dark ones.
 * A colour changed here belongs in that table too, or the panels stop matching what is drawn on
 * them.
 */
public final class EssentialColors {
    /**
     * One theme's colours.
     *
     * @param hudBackground the panel drawn over the world, which is see-through on purpose
     * @param rowHover laid over the row of a panel that the mouse is on
     * @param accentButtonText text of the blue and red buttons, whose colour does not change with
     *        the theme, so the text on them cannot either
     */
    private record Palette(int background, int border, int modalOutline, int overlayDim,
                           int hudBackground, int rowHover,
                           int screenTitle, int modalText,
                           int tabText, int tabTextHovered, int tabTextSelected,
                           int inputText, int inputPlaceholder,
                           int cardBalance, int scrollbar, int error, int success, int warning,
                           int buttonText, int accentButtonText,
                           int buttonTextDisabled, int flatButtonTextDisabled) {}

    /** One stop of the gradient theme: a colour and where along the panel it sits. */
    public record Stop(int color, float position) {}

    private static final Palette DARK = new Palette(
            0xFF181818, 0xFF232323, 0xFF474747, 0x33000000,
            0xD8181818, 0x26FFFFFF,
            0xFFE5E5E5, 0xFFE2E2E2,
            0xFFBDBDBD, 0xFFE2E2E2, 0xFF2995FC,
            0xFFE2E2E2, 0xFFBFBFBF,
            0xFF747474, 0xFF5C5C5C, 0xFFFF3333, 0xFF4CC26A, 0xFFE5A50A,
            0xFFE2E2E2, 0xFFE2E2E2,
            0xFFA0A0A0, 0xFFBFBFBF);

    // Grey rather than white, which glared; the text on it is black, or near enough to still tell
    // an unselected tab from a hovered one.
    private static final Palette LIGHT = new Palette(
            0xFFD5D5D5, 0xFFC5C5C5, 0xFF9A9A9A, 0x33000000,
            0xD8D5D5D5, 0x1F000000,
            0xFF000000, 0xFF000000,
            0xFF2E2E2E, 0xFF000000, 0xFF0D5FB3,
            0xFF000000, 0xFF505050,
            0xFF383838, 0xFF8A8A8A, 0xFFB71C1C, 0xFF1E7B34, 0xFF9A6700,
            0xFF000000, 0xFFF2F2F2,
            0xFF666666, 0xFF5E5E5E);

    /** The gradient palette, rebuilt only when the colours it is made from change. */
    private static @Nullable Palette cachedGradient;
    private static String cachedGradientKey = "";

    private EssentialColors() {}

    /** Whether the light theme is the one in use, for the two places that pick a texture. */
    public static boolean light() {
        return config().theme == Theme.LIGHT;
    }

    /** Whether the gradient theme is the one in use. */
    public static boolean gradient() {
        return config().theme == Theme.GRADIENT;
    }

    /**
     * Which chrome the buttons, fields and knobs should be drawn in: light for the light theme and
     * for a gradient with dark text, dark otherwise. The gradient's backgrounds are the player's
     * colours, but its text decides whether the controls around them are light or dark.
     */
    public static boolean lightChrome() {
        return gradient() ? luminance(gradientTextColor()) < 0.5 : light();
    }

    /**
     * Whether text is drawn with a shadow. Minecraft's shadow is a darker copy of the glyph, which
     * under dark text on a light panel only smears it, so dark text goes without.
     */
    public static boolean textShadow() {
        return gradient() ? luminance(gradientTextColor()) >= 0.5 : !light();
    }

    public static int background() {
        return palette().background();
    }

    public static int border() {
        return palette().border();
    }

    public static int modalOutline() {
        return palette().modalOutline();
    }

    public static int overlayDim() {
        return palette().overlayDim();
    }

    /**
     * The veil over the game behind the mod's screens. Always dark: the panels carry the theme's
     * own colours, and a dark veil keeps the light theme from flashing white behind them. Text drawn
     * straight on it uses {@link #onDimText()} and friends rather than the panel colours.
     */
    public static int screenDim() {
        return 0x99000000;
    }

    /** A lighter veil, for the HUD editor where the world has to stay visible. */
    public static int softDim() {
        return 0x66000000;
    }

    /** The screen veil plus the New Year snow, drawn before any panel. */
    public static Surface screenSurface() {
        return (context, component) -> {
            context.fill(component.x(), component.y(), component.x() + component.width(),
                    component.y() + component.height(), screenDim());
            Snowfall.render(context, component.x(), component.y(), component.width(), component.height());
        };
    }

    /** Text drawn straight on the dark veil, outside any panel: tabs, hints, editor titles. */
    public static int onDimText() {
        return 0xFFE2E2E2;
    }

    public static int onDimMuted() {
        return 0xFFBDBDBD;
    }

    public static int onDimSelected() {
        return 0xFF5AA9FF;
    }

    public static int hudBackground() {
        return palette().hudBackground();
    }

    public static int rowHover() {
        return palette().rowHover();
    }

    public static int screenTitle() {
        return palette().screenTitle();
    }

    public static int modalText() {
        return palette().modalText();
    }

    public static int tabText() {
        return palette().tabText();
    }

    public static int tabTextHovered() {
        return palette().tabTextHovered();
    }

    public static int tabTextSelected() {
        return palette().tabTextSelected();
    }

    public static int inputText() {
        return palette().inputText();
    }

    public static int inputPlaceholder() {
        return palette().inputPlaceholder();
    }

    public static int cardBalance() {
        return palette().cardBalance();
    }

    public static int scrollbar() {
        return palette().scrollbar();
    }

    public static int error() {
        return palette().error();
    }

    public static int success() {
        return palette().success();
    }

    public static int warning() {
        return palette().warning();
    }

    /** The colour of the API status mark: green, amber or red, grey before anything was asked. */
    public static int apiStatus(ApiStatus.State state) {
        return switch (state) {
            case UNKNOWN -> cardBalance();
            case OK -> success();
            case SLOW -> warning();
            case DOWN -> error();
        };
    }

    public static int buttonText() {
        return palette().buttonText();
    }

    public static int accentButtonText() {
        return palette().accentButtonText();
    }

    public static int buttonTextDisabled() {
        return palette().buttonTextDisabled();
    }

    public static int flatButtonTextDisabled() {
        return palette().flatButtonTextDisabled();
    }

    // --- The gradient theme -------------------------------------------------------------------

    /** The text colour of the gradient theme, parsed; white when the setting is not a colour. */
    public static int gradientTextColor() {
        return parseColor(config().gradientTextColor, 0xFFFFFFFF);
    }

    /**
     * The stops of the gradient, sorted by position and guaranteed to be at least two. Bad colours
     * and out-of-range positions are clamped rather than dropped, so a half-typed setting still
     * draws something sensible.
     */
    public static List<Stop> gradientStops() {
        List<Stop> stops = new ArrayList<>();

        if (config().gradientStops != null) {
            for (SPWorldsPayConfig.GradientStop stop : config().gradientStops) {
                if (stop != null) {
                    stops.add(new Stop(parseColor(stop.color, 0xFFFFFFFF), clamp01(stop.position)));
                }
            }
        }

        if (stops.isEmpty()) {
            stops.add(new Stop(0xFF1B2A4A, 0F));
            stops.add(new Stop(0xFFB83B5E, 1F));
        } else if (stops.size() == 1) {
            stops.add(new Stop(stops.getFirst().color(), 1F));
        }

        stops.sort(Comparator.comparingDouble(Stop::position));
        return stops;
    }

    /** The colour of the gradient at {@code t}, from 0 at the top of the panel to 1 at the bottom. */
    public static int gradientAt(float t, List<Stop> stops) {
        float value = clamp01(t);

        if (value <= stops.getFirst().position()) {
            return stops.getFirst().color();
        }

        for (int i = 1; i < stops.size(); i++) {
            Stop right = stops.get(i);
            Stop left = stops.get(i - 1);

            if (value <= right.position()) {
                float span = right.position() - left.position();
                float mix = span <= 0 ? 1F : (value - left.position()) / span;
                return mix(left.color(), right.color(), mix);
            }
        }

        return stops.getLast().color();
    }

    /** The colour of the gradient at {@code t} with the stops of the config. */
    public static int gradientAt(float t) {
        return gradientAt(t, gradientStops());
    }

    /** The panel colour at {@code t}: the gradient there, or the flat background of the other themes. */
    public static int panelBackgroundAt(float t) {
        return gradient() ? gradientAt(clamp01(t)) : background();
    }

    /**
     * The sponsor's accent colour made readable on {@code background}: the hue is kept, but a colour
     * that is too close to the panel is lightened (on dark) or darkened (on light) until it contrasts.
     * This is what keeps the pinned sponsor visible in the dark, light and custom gradient themes.
     */
    public static int readableAccent(int background, int accent) {
        boolean dark = luminance(background) < 0.5F;
        int color = accent | 0xFF000000;

        for (int i = 0; i < 10; i++) {
            if (contrast(color, background) >= 3.0) {
                return color;
            }

            color = mix(color, dark ? 0xFFFFFFFF : 0xFF101010, 0.16F);
        }

        return dark ? 0xFFFFFFFF : 0xFF101010;
    }

    /** WCAG-style contrast ratio, used only to decide whether a sponsor colour needs a nudge. */
    private static double contrast(int first, int second) {
        double a = relativeLuminance(first);
        double b = relativeLuminance(second);
        double lighter = Math.max(a, b);
        double darker = Math.min(a, b);
        return (lighter + 0.05) / (darker + 0.05);
    }

    private static double relativeLuminance(int color) {
        double r = srgb((color >> 16) & 255);
        double g = srgb((color >> 8) & 255);
        double b = srgb(color & 255);
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    private static double srgb(int channel) {
        double value = channel / 255.0;
        return value <= 0.03928 ? value / 12.92 : Math.pow((value + 0.055) / 1.055, 2.4);
    }

    /** Fills a rounded panel with the theme's background, gradient or flat. */
    public static void fillPanel(GuiGraphics graphics, int x, int y, int width, int height, int radius) {
        if (!gradient()) {
            Shapes.rounded(graphics, x, y, width, height, radius, background());
            return;
        }

        int r = Math.max(0, Math.min(radius, Math.min(width, height) / 2));
        List<Stop> stops = gradientStops();

        for (int i = 0; i < height; i++) {
            int inset = 0;

            if (i < r) {
                double dy = r - i - 0.5;
                inset = (int) Math.round(r - Math.sqrt(r * r - dy * dy));
            } else if (i >= height - r) {
                double dy = r - (height - i - 1) - 0.5;
                inset = (int) Math.round(r - Math.sqrt(r * r - dy * dy));
            }

            graphics.fill(x + inset, y + i, x + width - inset, y + i + 1,
                    gradientAt(height <= 1 ? 0F : (i + 0.5F) / height, stops));
        }
    }

    /** A rounded panel in the current theme, gradient included, with the usual thin edge. */
    public static Surface panelSurface(int radius) {
        return (context, component) -> {
            fillPanel(context, component.x(), component.y(), component.width(), component.height(), radius);
            Shapes.roundedOutline(context, component.x(), component.y(), component.width(), component.height(),
                    radius, modalOutline());
        };
    }

    /** {@code #RRGGBB}, or {@code #AARRGGBB}, or {@code null} if it is neither. */
    public static boolean isHexColor(String value) {
        if (value == null) {
            return false;
        }

        String hex = value.startsWith("#") ? value.substring(1) : value;

        if (hex.length() != 6 && hex.length() != 8) {
            return false;
        }

        for (int i = 0; i < hex.length(); i++) {
            if (Character.digit(hex.charAt(i), 16) < 0) {
                return false;
            }
        }

        return true;
    }

    /** Parses {@code #RRGGBB}, {@code RRGGBB}, {@code #RGB} or {@code #AARRGGBB}. */
    public static int parseColor(String value, int fallback) {
        if (value == null) {
            return fallback;
        }

        String hex = value.trim();

        if (hex.startsWith("#")) {
            hex = hex.substring(1);
        }

        if (hex.length() == 3) {
            hex = "" + hex.charAt(0) + hex.charAt(0) + hex.charAt(1) + hex.charAt(1)
                    + hex.charAt(2) + hex.charAt(2);
        }

        if (hex.length() != 6 && hex.length() != 8) {
            return fallback;
        }

        try {
            long parsed = Long.parseLong(hex, 16);
            return hex.length() == 6 ? 0xFF000000 | (int) parsed : (int) parsed;
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    /** {@code #RRGGBB} of an opaque colour. */
    public static String formatColor(int color) {
        return String.format(Locale.ROOT, "#%06X", color & 0xFFFFFF);
    }

    private static float clamp01(float value) {
        return Math.max(0F, Math.min(1F, value));
    }

    private static int mix(int from, int to, float amount) {
        int a = Math.round(((from >>> 24) & 255) * (1 - amount) + ((to >>> 24) & 255) * amount);
        int r = Math.round(((from >> 16) & 255) * (1 - amount) + ((to >> 16) & 255) * amount);
        int g = Math.round(((from >> 8) & 255) * (1 - amount) + ((to >> 8) & 255) * amount);
        int b = Math.round((from & 255) * (1 - amount) + (to & 255) * amount);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static int withAlpha(int color, int alpha) {
        return (alpha << 24) | (color & 0xFFFFFF);
    }

    private static float luminance(int color) {
        float r = ((color >> 16) & 255) / 255F;
        float g = ((color >> 8) & 255) / 255F;
        float b = (color & 255) / 255F;
        return 0.299F * r + 0.587F * g + 0.114F * b;
    }

    private static Palette palette() {
        if (gradient()) {
            return gradientPalette();
        }

        return light() ? LIGHT : DARK;
    }

    private static Palette gradientPalette() {
        String key = gradientKey();

        if (cachedGradient != null && key.equals(cachedGradientKey)) {
            return cachedGradient;
        }

        int text = gradientTextColor();
        Palette base = lightChrome() ? LIGHT : DARK;

        Palette palette = new Palette(
                gradientAt(0.5F), lightChrome() ? 0x40FFFFFF : 0x40000000, withAlpha(text, 0x66), 0x33000000,
                withAlpha(gradientAt(0.5F), 0xE0), withAlpha(text, 0x22),
                text, text,
                withAlpha(text, 0xAA), text, text,
                text, withAlpha(text, 0x88),
                text, withAlpha(text, 0x66), base.error(), base.success(), base.warning(),
                base.buttonText(), base.accentButtonText(),
                base.buttonTextDisabled(), base.flatButtonTextDisabled());

        cachedGradient = palette;
        cachedGradientKey = key;
        return palette;
    }

    /** Changes whenever the gradient settings do, so the palette above can be kept between frames. */
    private static String gradientKey() {
        StringBuilder key = new StringBuilder(config().gradientTextColor);

        if (config().gradientStops != null) {
            for (SPWorldsPayConfig.GradientStop stop : config().gradientStops) {
                if (stop != null) {
                    key.append('|').append(stop.color).append('@').append(stop.position);
                }
            }
        }

        return key.toString();
    }

    private static SPWorldsPayConfig config() {
        return SPWorldsPayConfig.get();
    }
}
