package ru.foxanto.spworldspay.gui.overlay;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;
import ru.foxanto.spworldspay.api.ApiStatus;
import ru.foxanto.spworldspay.config.AmountFormat;
import ru.foxanto.spworldspay.gui.EssentialColors;
import ru.foxanto.spworldspay.util.CardInfoCache.Row;

import java.util.ArrayList;
import java.util.List;

/**
 * Draws a list of cards as a small panel: a colour strip, the name, optionally the number, and the
 * balance on the right. The HUD, the inventory and the HUD position editor all draw it the same way.
 *
 * <p>While the API is slow or down a line under the cards says so (see {@link ApiStatus#problem()}),
 * so a balance that stopped updating is not taken for the real one.
 *
 * <p>Plain {@link GuiGraphics} calls rather than owo components: the HUD has no screen to host a
 * component tree, and the panel is simple enough not to need one.
 */
public final class CardPanel {
    public static final int PADDING = 4;
    private static final int STRIP_WIDTH = 2;
    private static final int CHIP_WIDTH = 10;
    private static final int STRIP_GAP = 4;
    private static final int ROW_HEIGHT = 9;
    private static final int ROW_GAP = 3;
    private static final int COLUMN_GAP = 8;
    /** Header height, the header's own line plus the gap under it. */
    private static final int HEADER_HEIGHT = 9 + 5;

    /** The mark in front of a card that says whether it is on the HUD. */
    private static final String FAVOURITE = "★";
    private static final String NOT_FAVOURITE = "☆";
    private static final int FAVOURITE_GAP = 4;

    private static final String STATUS_MARK = "●";
    private static final int STATUS_GAP = 4;

    /** A rectangle on screen, for whoever has to tell whether it was clicked. */
    public record Bounds(int x, int y, int width, int height) {
        public boolean contains(double mouseX, double mouseY) {
            return mouseX >= this.x && mouseX < this.x + this.width
                    && mouseY >= this.y && mouseY < this.y + this.height;
        }

        public boolean intersects(int x, int y, int width, int height) {
            return x < this.x + this.width && x + width > this.x
                    && y < this.y + this.height && y + height > this.y;
        }
    }

    /**
     * What to draw.
     *
     * @param header a title line above the cards, or {@code null} for none
     * @param headerReserve width kept free at the right of the header, for buttons drawn over it
     * @param showNumbers whether to show each card's number after its name
     * @param favourites whether each row carries the star that puts the card on the HUD
     * @param hud the in-game look: a grey see-through box like the F3 screen, no outline, the same
     *            in the light and the dark theme, since it sits over the world rather than a panel
     */
    public record Style(@Nullable Component header, int headerReserve, boolean showNumbers,
                        boolean favourites, boolean hud) {
        public Style(@Nullable Component header, int headerReserve, boolean showNumbers, boolean favourites) {
            this(header, headerReserve, showNumbers, favourites, false);
        }
    }

    /** The F3 screen's box and text, which the HUD look copies. */
    public static final int HUD_BACKGROUND = 0x90505050;
    public static final int HUD_TEXT = 0xFFE0E0E0;
    public static final int HUD_DIM = 0xFFA8A8A8;

    private CardPanel() {}

    public static int width(Font font, List<Row> rows, Style style) {
        int left = 0;
        int right = 0;

        for (Row row : rows) {
            left = Math.max(left, font.width(label(row, style)));
            right = Math.max(right, font.width(balance(row)));
        }

        int content = favouriteWidth(font, style) + stripWidth(style) + STRIP_GAP + left + COLUMN_GAP + right;

        if (style.header() != null) {
            content = Math.max(content, font.width(style.header()) + COLUMN_GAP + style.headerReserve());
        }

        Component status = ApiStatus.problem();

        if (status != null) {
            content = Math.max(content, statusWidth(font, status));
        }

        return content + PADDING * 2;
    }

    public static int height(List<Row> rows, Style style) {
        int content = rows.size() * ROW_HEIGHT + Math.max(0, rows.size() - 1) * ROW_GAP;

        if (style.header() != null) {
            content += HEADER_HEIGHT;
        }

        if (ApiStatus.problem() != null) {
            content += ROW_GAP + ROW_HEIGHT;
        }

        return content + PADDING * 2;
    }

    /** The y of the header line, for whoever draws buttons into it. */
    public static int headerY(int y) {
        return y + PADDING;
    }

    public static void render(GuiGraphics graphics, Font font, List<Row> rows, Style style, int x, int y) {
        // No mouse to speak of on the HUD, so nothing can be hovered.
        render(graphics, font, rows, style, x, y, Integer.MIN_VALUE, Integer.MIN_VALUE);
    }

    /**
     * Draws the panel and hands back where each row ended up, in the order the rows were given.
     *
     * <p>Only the panel that takes clicks has any use for that; the rest call
     * {@link #render(GuiGraphics, Font, List, Style, int, int)} and ignore it.
     */
    public static List<Bounds> render(GuiGraphics graphics, Font font, List<Row> rows, Style style,
                                      int x, int y, int mouseX, int mouseY) {
        int width = width(font, rows, style);
        int height = height(rows, style);

        if (style.hud()) {
            graphics.fill(x, y, x + width, y + height, HUD_BACKGROUND);
        } else {
            // In the wallet's look: a rounded panel of the theme's background (or gradient) with a thin edge.
            EssentialColors.fillPanel(graphics, x, y, width, height, 4);
            ru.foxanto.spworldspay.gui.Shapes.roundedOutline(graphics, x, y, width, height, 4, EssentialColors.modalOutline());
        }

        int top = y + PADDING;

        if (style.header() != null) {
            graphics.drawString(font, style.header(), x + PADDING, top, EssentialColors.screenTitle(), EssentialColors.textShadow());
            top += HEADER_HEIGHT;
        }

        List<Bounds> bounds = new ArrayList<>(rows.size());
        int left = x + PADDING + favouriteWidth(font, style);

        for (Row row : rows) {
            Bounds rowBounds = new Bounds(x + PADDING, top - 1, width - PADDING * 2, ROW_HEIGHT + 1);
            boolean hovered = style.favourites() && rowBounds.contains(mouseX, mouseY);

            if (hovered) {
                ru.foxanto.spworldspay.gui.Shapes.rounded(graphics, rowBounds.x() - 1, rowBounds.y() - 1,
                        rowBounds.width() + 2, rowBounds.height() + 2, 2, EssentialColors.rowHover());
            }

            if (style.favourites()) {
                String mark = row.favourite() ? ru.foxanto.spworldspay.gui.Icons.STAR : ru.foxanto.spworldspay.gui.Icons.STAR_OFF;
                int color = row.favourite()
                        ? EssentialColors.tabTextSelected()
                        : hovered ? EssentialColors.tabTextHovered() : EssentialColors.cardBalance();

                graphics.drawString(font, mark, x + PADDING, top, color, EssentialColors.textShadow());
            }

            int color = row.color() == null ? EssentialColors.modalOutline() : row.color();
            if (style.hud()) {
                graphics.fill(left, top - 1, left + STRIP_WIDTH, top + ROW_HEIGHT, color);
            } else {
                // A tiny bank card in the card's colour, like the stack in the wallet.
                ru.foxanto.spworldspay.gui.Shapes.rounded(graphics, left, top, CHIP_WIDTH, 7, 2, color);
                graphics.fill(left + 2, top + 2, left + CHIP_WIDTH - 2, top + 3, 0x55FFFFFF);
            }

            graphics.drawString(font, label(row, style), left + stripWidth(style) + STRIP_GAP, top,
                    style.hud() ? HUD_TEXT : EssentialColors.modalText(), !style.hud() && EssentialColors.textShadow());

            Component balance = balance(row);
            int balanceColor = row.failed()
                    ? (style.hud() ? 0xFFFF5555 : EssentialColors.error())
                    : (style.hud() ? HUD_DIM : EssentialColors.tabText());
            graphics.drawString(font, balance, x + width - PADDING - font.width(balance), top,
                    balanceColor, !style.hud() && EssentialColors.textShadow());

            bounds.add(rowBounds);
            top += ROW_HEIGHT + ROW_GAP;
        }

        Component status = ApiStatus.problem();

        if (status != null) {
            graphics.drawString(font, STATUS_MARK, x + PADDING, top,
                    EssentialColors.apiStatus(ApiStatus.state()), EssentialColors.textShadow());
            graphics.drawString(font, status, x + PADDING + font.width(STATUS_MARK) + STATUS_GAP, top,
                    style.hud() ? HUD_DIM : EssentialColors.cardBalance(), !style.hud() && EssentialColors.textShadow());
        }

        return bounds;
    }

    /** The colour mark in front of a card: a strip on the HUD, a mini card by the inventory. */
    private static int stripWidth(Style style) {
        return style.hud() ? STRIP_WIDTH : CHIP_WIDTH;
    }

    private static int statusWidth(Font font, Component status) {
        return font.width(STATUS_MARK) + STATUS_GAP + font.width(status);
    }

    /** Room taken by the star column, which the two marks share so rows never shift about. */
    private static int favouriteWidth(Font font, Style style) {
        if (!style.favourites()) {
            return 0;
        }

        return Math.max(font.width(FAVOURITE), font.width(NOT_FAVOURITE)) + FAVOURITE_GAP;
    }

    private static Component label(Row row, Style style) {
        if (!style.showNumbers() || row.number() == null) {
            return Component.literal(row.name());
        }

        return Component.literal(row.name())
                .append(Component.literal(" #" + row.number()).withColor(EssentialColors.cardBalance()));
    }

    private static Component balance(Row row) {
        if (row.balance() != null) {
            return AmountFormat.card(row.balance());
        }

        if (row.failure() == null) {
            return Component.literal("…");
        }

        // The status line under the cards already says what is wrong with the API; only a card's
        // own trouble, such as a bad token, needs saying on its row.
        return row.failure().apiWide() ? Component.literal("—") : row.failure().shortDescription();
    }
}
