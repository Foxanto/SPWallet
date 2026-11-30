package ru.foxanto.spworldspay.gui.component;

import io.wispforest.owo.ui.base.BaseUIComponent;
import io.wispforest.owo.ui.core.CursorStyle;
import io.wispforest.owo.ui.core.OwoUIGraphics;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;
import ru.foxanto.spworldspay.gui.EssentialColors;
import ru.foxanto.spworldspay.gui.Shapes;

import java.util.function.Consumer;
import java.util.function.Function;

/**
 * A flat slider for a numeric setting, with its value written to the right of the track.
 *
 * <p>Clicking the track jumps to that spot, dragging moves the value with the mouse, and the wheel
 * steps it. {@code onChange} is called while dragging and {@code onCommit} once the mouse is let go
 * or the wheel stops, which is when the screen writes the config to disk.
 */
public class SettingSlider extends BaseUIComponent {
    private static final int WIDTH = 150;
    private static final int HEIGHT = 16;
    private static final int TRACK_WIDTH = 96;
    private static final int TRACK_HEIGHT = 6;
    private static final int KNOB = 10;
    private static final int TEXT_GAP = 6;

    private final double min;
    private final double max;
    private final double step;
    private final Function<Double, Component> format;
    private final Consumer<Double> onChange;
    private final Runnable onCommit;

    private double value;
    private boolean dragging;

    public SettingSlider(double min, double max, double step, double value,
                         Function<Double, Component> format,
                         Consumer<Double> onChange, Runnable onCommit) {
        this.min = min;
        this.max = max;
        this.step = step;
        this.format = format;
        this.onChange = onChange;
        this.onCommit = onCommit;
        this.value = snap(value);

        this.sizing(Sizing.fixed(WIDTH), Sizing.fixed(HEIGHT));
        this.cursorStyle(CursorStyle.HORIZONTAL_RESIZE);
    }

    /** The value as the config keeps it, stepped to a whole {@link #step} and inside the range. */
    private double snap(double raw) {
        double stepped = this.min + Math.round((raw - this.min) / this.step) * this.step;
        return Mth.clamp(stepped, this.min, this.max);
    }

    private void set(double raw) {
        double next = snap(raw);

        if (next == this.value) {
            return;
        }

        this.value = next;
        this.onChange.accept(next);
    }

    private void setFromMouse(double localX) {
        this.set(this.min + Mth.clamp(localX / TRACK_WIDTH, 0, 1) * (this.max - this.min));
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

        this.dragging = true;
        this.setFromMouse(click.x());
        return true;
    }

    @Override
    public boolean onMouseDrag(MouseButtonEvent drag, double deltaX, double deltaY) {
        if (this.dragging) {
            this.setFromMouse(drag.x());
            return true;
        }

        return super.onMouseDrag(drag, deltaX, deltaY);
    }

    @Override
    public boolean onMouseUp(MouseButtonEvent click) {
        if (this.dragging) {
            this.dragging = false;
            this.onCommit.run();
            return true;
        }

        return super.onMouseUp(click);
    }

    @Override
    public boolean onMouseScroll(double mouseX, double mouseY, double amount) {
        double before = this.value;
        this.set(this.value + amount * this.step);

        if (this.value != before) {
            this.onCommit.run();
        }

        return true;
    }

    @Override
    public boolean onKeyPress(KeyEvent input) {
        if (input.key() == GLFW.GLFW_KEY_LEFT || input.key() == GLFW.GLFW_KEY_RIGHT) {
            double before = this.value;
            this.set(this.value + (input.key() == GLFW.GLFW_KEY_RIGHT ? this.step : -this.step));

            if (this.value != before) {
                this.onCommit.run();
            }

            return true;
        }

        return super.onKeyPress(input);
    }

    @Override
    public void draw(OwoUIGraphics graphics, int mouseX, int mouseY, float partialTicks, float delta) {
        int x = this.x();
        int y = this.y();
        int trackY = y + (this.height - TRACK_HEIGHT) / 2;

        Shapes.rounded(graphics, x, trackY, TRACK_WIDTH, TRACK_HEIGHT, TRACK_HEIGHT / 2,
                EssentialColors.lightChrome() ? 0x33000000 : 0x33FFFFFF);

        double fraction = (this.value - this.min) / (this.max - this.min);
        int filled = (int) Math.round(fraction * TRACK_WIDTH);

        if (filled > 0) {
            Shapes.rounded(graphics, x, trackY, filled, TRACK_HEIGHT, TRACK_HEIGHT / 2,
                    EssentialColors.tabTextSelected());
        }

        int knobCenter = x + (int) Math.round(fraction * TRACK_WIDTH);
        int knobX = Mth.clamp(knobCenter - KNOB / 2, x, x + TRACK_WIDTH - KNOB);
        Shapes.rounded(graphics, knobX, y + (this.height - KNOB) / 2, KNOB, KNOB, KNOB / 2,
                EssentialColors.lightChrome() ? 0xFFFFFFFF : 0xFFE2E2E2);
        Shapes.roundedOutline(graphics, knobX, y + (this.height - KNOB) / 2, KNOB, KNOB, KNOB / 2,
                EssentialColors.modalOutline());

        Font font = Minecraft.getInstance().font;
        Component text = this.format.apply(this.value);
        graphics.drawString(font, text, x + TRACK_WIDTH + TEXT_GAP,
                y + (this.height - 8) / 2, EssentialColors.modalText(), EssentialColors.textShadow());
    }
}
