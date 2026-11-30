package ru.foxanto.spworldspay.gui.component;

import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.network.chat.Component;
import ru.foxanto.spworldspay.gui.EssentialColors;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * A row of text tabs with exactly one of them selected, used both for the SP/SPm switch and for the
 * transfer mode switch.
 *
 * @param <T> what a tab stands for, usually an enum constant
 */
public class TabBar<T> extends FlowLayout {
    private final List<TransparentButton> tabs = new ArrayList<>();
    private final Map<T, TransparentButton> byValue = new HashMap<>();

    private final @org.jetbrains.annotations.Nullable Function<T, Component> tooltips;
    private final int textColor;
    private final int hoverColor;
    private final int selectedColor;

    public TabBar(List<T> values, T selected, Function<T, Component> label, Consumer<T> onSelect) {
        this(values, selected, label, null, onSelect);
    }

    /** With a tooltip per tab, for tabs that show only an icon. */
    public TabBar(List<T> values, T selected, Function<T, Component> label,
                  @org.jetbrains.annotations.Nullable Function<T, Component> tooltips, Consumer<T> onSelect) {
        this(values, selected, label, tooltips, EssentialColors.tabText(), EssentialColors.tabTextHovered(),
                EssentialColors.tabTextSelected(), onSelect);
    }

    /**
     * With explicit colours, for the tabs that sit outside the panels and are drawn on the dark veil
     * rather than on a panel of the theme.
     */
    public TabBar(List<T> values, T selected, Function<T, Component> label,
                  @org.jetbrains.annotations.Nullable Function<T, Component> tooltips,
                  int textColor, int hoverColor, int selectedColor, Consumer<T> onSelect) {
        super(Sizing.content(), Sizing.content(), Algorithm.HORIZONTAL);
        this.tooltips = tooltips;
        this.textColor = textColor;
        this.hoverColor = hoverColor;
        this.selectedColor = selectedColor;

        this.gap(13);

        for (T value : values) {
            TransparentButton tab = new TransparentButton(label.apply(value),
                    this.textColor,
                    this.hoverColor,
                    this.selectedColor,
                    button -> {});

            tab.shadow(EssentialColors.textShadow());
            if (this.tooltips != null) tab.tooltip(this.tooltips.apply(value));
            tab.selected = value.equals(selected);

            tab.onPress(button -> {
                for (TransparentButton other : this.tabs) {
                    other.selected = false;
                }

                tab.selected = true;
                onSelect.accept(value);
            });

            this.tabs.add(tab);
            this.byValue.put(value, tab);
            this.child(tab);
        }
    }

    /** Selects a tab from code, exactly as pressing it would, {@code onSelect} included. */
    public void select(T value) {
        TransparentButton tab = this.byValue.get(value);

        if (tab != null) {
            tab.press();
        }
    }
}
