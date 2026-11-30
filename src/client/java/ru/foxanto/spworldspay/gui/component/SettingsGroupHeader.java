package ru.foxanto.spworldspay.gui.component;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import ru.foxanto.spworldspay.gui.EssentialColors;
import ru.foxanto.spworldspay.gui.Icons;
import ru.foxanto.spworldspay.gui.Shapes;

import java.util.function.Consumer;

/**
 * The bar of a settings group: its icon and name on the left, a chevron on the right that points
 * down while the group is open. Clicking anywhere on the bar folds the group away.
 */
public class SettingsGroupHeader extends ButtonComponent {
    private boolean expanded;

    public SettingsGroupHeader(Component message, boolean expanded, Consumer<ButtonComponent> onPress) {
        super(message, onPress);

        this.expanded = expanded;
        this.sizing(Sizing.fill(100), Sizing.fixed(18));
    }

    public void expanded(boolean expanded) {
        this.expanded = expanded;
    }

    @Override
    public void renderContents(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        if (this.isHovered()) {
            Shapes.rounded(graphics, this.getX(), this.getY(), this.width, this.height, 3, EssentialColors.rowHover());
        }

        Font font = Minecraft.getInstance().font;
        graphics.drawString(font, this.getMessage(), this.getX() + 5, this.getY() + (this.height - 8) / 2,
                EssentialColors.tabTextSelected(), EssentialColors.textShadow());
        graphics.drawString(font, this.expanded ? Icons.CHEVRON_DOWN : Icons.RIGHT,
                this.getX() + this.width - 12, this.getY() + (this.height - 8) / 2,
                EssentialColors.tabText(), EssentialColors.textShadow());
    }
}
