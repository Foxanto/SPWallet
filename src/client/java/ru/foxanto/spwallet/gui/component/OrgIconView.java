package ru.foxanto.spwallet.gui.component;

import io.wispforest.owo.ui.base.BaseUIComponent;
import io.wispforest.owo.ui.core.OwoUIGraphics;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import org.jetbrains.annotations.Nullable;
import ru.foxanto.spwallet.connect.OrgIcons;
import ru.foxanto.spwallet.gui.Shapes;

import java.util.Locale;

/** Иконка организации, а пока её нет — скруглённый квадрат её цвета с первой буквой названия. */
public class OrgIconView extends BaseUIComponent {
    private final @Nullable String icon;
    private final int color;
    private final String letter;

    public OrgIconView(int size, @Nullable String icon, int color, String name) {
        this.icon = icon;
        this.color = color;
        this.letter = name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(Locale.ROOT);
        this.sizing(Sizing.fixed(size), Sizing.fixed(size));
    }

    @Override
    public void draw(OwoUIGraphics g, int mouseX, int mouseY, float partialTicks, float delta) {
        draw(g, this.icon, this.color, this.letter, this.x, this.y, this.width);
    }

    /** То же для тех, кто рисует сам, без компонента (HUD). */
    public static void draw(GuiGraphics g, @Nullable String icon, int color, String letter, int x, int y, int size) {
        if (OrgIcons.draw(g, icon, x, y, size)) return;
        Shapes.rounded(g, x, y, size, size, Math.max(1, size / 5), 0xFF000000 | color);
        Font font = Minecraft.getInstance().font;
        String l = letter.isEmpty() ? "?" : letter.substring(0, 1).toUpperCase(Locale.ROOT);
        g.drawString(font, l, x + (size - font.width(l)) / 2 + 1, y + (size - 8) / 2 + 1, 0xFFFFFFFF, true);
    }

    @Override
    protected int determineHorizontalContentSize(Sizing sizing) {
        return this.width;
    }

    @Override
    protected int determineVerticalContentSize(Sizing sizing) {
        return this.height;
    }
}
