package ru.foxanto.spworldspay.gui.component;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import ru.foxanto.spworldspay.gui.EssentialColors;
import ru.foxanto.spworldspay.gui.Shapes;

import java.util.function.Consumer;

/**
 * A row of the settings screen's left column: an icon and a name, highlighted while its section is
 * the open one. Left aligned rather than centred, so the icons line up in a column.
 */
public class SettingsTab extends ButtonComponent {
    private static final int RADIUS = 4;

    private boolean selected;

    public SettingsTab(Component message, boolean selected, int width, Consumer<ButtonComponent> onPress) {
        super(message, onPress);

        this.selected = selected;
        this.sizing(Sizing.fixed(width), Sizing.fixed(20));
    }

    public void selected(boolean selected) {
        this.selected = selected;
    }

    @Override
    public void renderContents(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        int x = this.getX();
        int y = this.getY();

        if (this.selected || this.isHovered()) {
            Shapes.rounded(graphics, x, y, this.width, this.height, RADIUS, EssentialColors.rowHover());
        }

        if (this.selected) {
            Shapes.rounded(graphics, x, y + 4, 2, this.height - 8, 1, EssentialColors.tabTextSelected());
        }

        Font font = Minecraft.getInstance().font;
        int color = this.selected ? EssentialColors.tabTextSelected()
                : this.isHovered() ? EssentialColors.tabTextHovered()
                : EssentialColors.tabText();
        Component message = this.getMessage();

        graphics.drawString(font, message, x + (this.selected ? 9 : 7),
                y + (this.height - 8) / 2, color, EssentialColors.textShadow());
    }
}
