package ru.foxanto.spworldspay.gui.component;

import io.wispforest.owo.ui.core.OwoUIGraphics;
import net.minecraft.network.chat.Component;
import ru.foxanto.spworldspay.gui.Shapes;

import java.util.function.Consumer;

/** A sponsor link with a soft, layered neon glow in the sponsor's own colour. */
public class NeonSponsorButton extends TransparentButton {
    private final int glow;
    private final boolean glowEnabled;

    public NeonSponsorButton(Component message, int textColor, int glowColor, boolean glowEnabled,
                             Consumer<TransparentButton> onPress) {
        super(message, textColor, textColor, textColor, onPress);
        this.glow = glowColor;
        this.glowEnabled = glowEnabled;
    }

    @Override
    public void draw(OwoUIGraphics context, int mouseX, int mouseY, float partialTicks, float delta) {
        if (this.glowEnabled) {
            int x = this.x();
            int y = this.y();
            int width = this.width();
            int height = this.height();

            // Several low-alpha rounded layers instead of one hard outline: that is what reads as a glow.
            for (int layer = 5; layer >= 1; layer--) {
                int alpha = 0x08 + (5 - layer) * 0x05;
                Shapes.rounded(context, x - layer, y - layer, width + layer * 2, height + layer * 2,
                        6 + layer, (this.glow & 0x00FFFFFF) | (alpha << 24));
            }
        }

        super.draw(context, mouseX, mouseY, partialTicks, delta);
    }
}
