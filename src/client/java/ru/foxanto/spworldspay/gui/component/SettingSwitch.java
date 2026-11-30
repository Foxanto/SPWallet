package ru.foxanto.spworldspay.gui.component;

import io.wispforest.owo.ui.base.BaseUIComponent;
import io.wispforest.owo.ui.core.CursorStyle;
import io.wispforest.owo.ui.core.OwoUIGraphics;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import org.lwjgl.glfw.GLFW;
import ru.foxanto.spworldspay.gui.EssentialColors;
import ru.foxanto.spworldspay.gui.Shapes;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * A rounded on/off switch, like the ones in a phone's settings.
 *
 * <p>The state is read through {@code state} on every frame rather than kept here, so it always
 * shows what the config says even when something else changed it. A click anywhere on the switch
 * flips it, as does Space or Enter while it is focused.
 */
public class SettingSwitch extends BaseUIComponent {
    private static final int WIDTH = 30;
    private static final int HEIGHT = 14;
    /** What the track turns when it is on, in both themes: the same green as the send button. */
    private static final int ON_COLOR = PillButton.GREEN;

    private final BooleanSupplier state;
    private final Consumer<Boolean> onChange;

    public SettingSwitch(BooleanSupplier state, Consumer<Boolean> onChange) {
        this.state = state;
        this.onChange = onChange;

        this.sizing(Sizing.fixed(WIDTH), Sizing.fixed(HEIGHT));
        this.cursorStyle(CursorStyle.HAND);
    }

    @Override
    public boolean canFocus(UIComponent.FocusSource source) {
        return true;
    }

    @Override
    public boolean onMouseDown(MouseButtonEvent click, boolean doubled) {
        if (click.button() != 0) {
            return super.onMouseDown(click, doubled);
        }

        this.flip();
        return true;
    }

    @Override
    public boolean onKeyPress(KeyEvent input) {
        if (input.key() == GLFW.GLFW_KEY_SPACE || input.key() == GLFW.GLFW_KEY_ENTER
                || input.key() == GLFW.GLFW_KEY_KP_ENTER) {
            this.flip();
            return true;
        }

        return super.onKeyPress(input);
    }

    private void flip() {
        this.onChange.accept(!this.state.getAsBoolean());
        Minecraft.getInstance().getSoundManager()
                .play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    @Override
    public void draw(OwoUIGraphics graphics, int mouseX, int mouseY, float partialTicks, float delta) {
        int x = this.x();
        int y = this.y();
        boolean on = this.state.getAsBoolean();

        int track = on
                ? ON_COLOR
                : (EssentialColors.lightChrome() ? 0xFFB0B0B0 : 0xFF3A3A3A);
        Shapes.rounded(graphics, x, y, this.width, this.height, this.height / 2, track);

        // A lighter edge while hovered, so the switch reads as clickable without moving.
        if (this.hovered) {
            Shapes.roundedOutline(graphics, x, y, this.width, this.height, this.height / 2,
                    EssentialColors.tabTextSelected());
        }

        int knob = this.height - 4;
        int knobX = on ? x + this.width - knob - 2 : x + 2;
        Shapes.rounded(graphics, knobX, y + 2, knob, knob, knob / 2,
                EssentialColors.lightChrome() ? 0xFFFFFFFF : 0xFFE2E2E2);
    }
}
