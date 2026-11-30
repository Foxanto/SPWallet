package ru.foxanto.spworldspay.gui.component;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.OverlayContainer;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Positioning;
import io.wispforest.owo.ui.core.Size;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.UIComponent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import ru.foxanto.spworldspay.gui.EssentialColors;
import ru.foxanto.spworldspay.gui.Icons;
import ru.foxanto.spworldspay.gui.Shapes;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * A setting that is one of a few named values, shown as a field with a chevron: clicking it drops
 * the list down over the screen, and picking a value closes it again.
 *
 * <p>The menu is put into the screen's root as an overlay, so it is not clipped by the settings
 * scroll box, following what the wallet does with its card menu.
 *
 * @param <T> what the values are, usually an enum constant
 */
public class SettingDropdown<T> extends ButtonComponent {
    private static final int HEIGHT = 16;
    private static final int CHEVRON_ROOM = 13;

    private final FlowLayout root;
    private final List<T> values;
    private final Function<T, Component> label;
    private final Consumer<T> onSelect;
    private final int width;

    private T selected;

    public SettingDropdown(FlowLayout root, List<T> values, T selected,
                           Function<T, Component> label, int width, Consumer<T> onSelect) {
        super(label.apply(selected), pressed -> {});

        this.root = root;
        this.values = values;
        this.label = label;
        this.onSelect = onSelect;
        this.width = width;
        this.selected = selected;

        this.sizing(Sizing.fixed(width), Sizing.fixed(HEIGHT));
        this.onPress(pressed -> this.openMenu());
    }

    @Override
    public void renderContents(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        EssentialTextBox.drawField(graphics, this.getX(), this.getY(), this.width, this.height, this.isHovered());

        Font font = Minecraft.getInstance().font;
        String text = this.label.apply(this.selected).getString();
        int room = this.width - CHEVRON_ROOM - 8;

        if (font.width(text) > room) {
            text = font.plainSubstrByWidth(text, room - font.width("…")) + "…";
        }

        graphics.drawString(font, text, this.getX() + 6, this.getY() + (this.height - 8) / 2,
                EssentialColors.inputText(), EssentialColors.textShadow());
        graphics.drawString(font, Icons.CHEVRON_DOWN, this.getX() + this.width - CHEVRON_ROOM,
                this.getY() + (this.height - 8) / 2, EssentialColors.tabText(), EssentialColors.textShadow());
    }

    private void openMenu() {
        AtomicReference<OverlayContainer<UIComponent>> overlay = new AtomicReference<>();

        FlowLayout menu = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
        menu.padding(Insets.of(4, 5, 4, 4));
        menu.gap(1);
        menu.surface(menuSurface());

        Font font = Minecraft.getInstance().font;
        int widest = 0;

        for (T value : this.values) {
            Component text = this.label.apply(value);
            widest = Math.max(widest, font.width(text));

            TransparentButton item = new TransparentButton(text,
                    value == this.selected ? EssentialColors.tabTextSelected() : EssentialColors.modalText(),
                    EssentialColors.tabTextHovered(), EssentialColors.tabTextSelected(),
                    pressed -> {
                        this.choose(value);
                        if (overlay.get() != null) overlay.get().remove();
                    });
            item.shadow(EssentialColors.textShadow());
            item.margins(Insets.vertical(1));
            menu.child(item);
        }

        menu.horizontalSizing(Sizing.fixed(Math.max(this.width, widest + 12)));

        int menuHeight = this.values.size() * 13 + 10;
        int x = this.getX();
        int y = this.getY() + this.height + 2;

        // Falls back to opening upwards near the bottom edge of the screen.
        Size screen = this.root.fullSize();
        if (y + menuHeight > screen.height()) {
            y = Math.max(2, this.getY() - menuHeight - 2);
        }

        menu.positioning(Positioning.absolute(x, y));

        FlowLayout layer = UIContainers.verticalFlow(Sizing.fill(100), Sizing.fill(100));
        layer.child(menu);

        OverlayContainer<UIComponent> container = UIContainers.overlay(layer);
        container.closeOnClick(true);
        container.surface(Surface.BLANK);
        overlay.set(container);
        this.root.child(container);
    }

    private void choose(T value) {
        this.selected = value;
        this.setMessage(this.label.apply(value));
        this.onSelect.accept(value);
    }

    private static Surface menuSurface() {
        return EssentialColors.panelSurface(4);
    }
}
