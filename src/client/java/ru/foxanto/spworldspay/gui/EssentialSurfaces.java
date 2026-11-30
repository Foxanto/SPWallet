package ru.foxanto.spworldspay.gui;

import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.util.NinePatchTexture;
import ru.foxanto.spworldspay.SPWorldsPay;

/** Nine-patch backgrounds for the panels the wallet screen is built from. */
public final class EssentialSurfaces {
    public static final Surface NAV_LEFT = panel("essential_nav_left");
    public static final Surface NAV_RIGHT = panel("essential_nav_right");
    public static final Surface PANEL_LEFT = panel("essential_panel_left");
    public static final Surface PANEL_RIGHT = panel("essential_panel_right");
    public static final Surface PANEL_RIGHT_TOP = panel("essential_panel_right_top");

    private EssentialSurfaces() {}

    /**
     * A panel background in both themes. Which one is drawn is decided per frame, so switching the
     * theme shows at once rather than when the screen is next opened.
     */
    private static Surface panel(String name) {
        var dark = SPWorldsPay.id("panel/" + name);
        var light = SPWorldsPay.id("light/panel/" + name);

        return (context, component) ->
                NinePatchTexture.draw(EssentialColors.lightChrome() ? light : dark, context, component);
    }
}
