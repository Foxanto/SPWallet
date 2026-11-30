package ru.foxanto.spworldspay.config;

import io.wispforest.owo.ui.base.BaseUIComponent;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.component.SpacerComponent;
import io.wispforest.owo.ui.component.UIComponents;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.OverlayContainer;
import io.wispforest.owo.ui.container.ScrollContainer;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.CursorStyle;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.OwoUIGraphics;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;
import ru.foxanto.spworldspay.gui.EssentialColors;
import ru.foxanto.spworldspay.gui.EssentialScreen;
import ru.foxanto.spworldspay.gui.Icons;
import ru.foxanto.spworldspay.gui.Shapes;
import ru.foxanto.spworldspay.gui.component.EssentialButton;
import ru.foxanto.spworldspay.gui.component.EssentialScrollContainer;
import ru.foxanto.spworldspay.gui.component.EssentialTextBox;
import ru.foxanto.spworldspay.gui.component.SettingSlider;
import ru.foxanto.spworldspay.gui.component.TransparentButton;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

/**
 * The editor of the gradient theme: a live preview, the colours with where each of them sits, and
 * the colour of the text.
 *
 * <p>The colours are drawn top to bottom in the order of their positions; a position of 0 is the
 * top of a panel and 1 the bottom. At least two colours stay, up to six can be added.
 */
public class GradientScreen extends EssentialScreen {
    private static final int MIN_STOPS = 2;
    private static final int MAX_STOPS = 6;
    /** Quick colours of the picker's little palette. */
    private static final int[] PALETTE = {
            0xFFFFFFFF, 0xFF000000, 0xFFE53935, 0xFFFB8C00, 0xFFFDD835,
            0xFF43A047, 0xFF00ACC1, 0xFF1E88E5, 0xFF8E24AA, 0xFFD81B60};

    private final @Nullable Screen parent;

    private @Nullable FlowLayout root;
    private @Nullable FlowLayout stops;

    public static Screen create(Screen parent) {
        return new GradientScreen(parent);
    }

    public GradientScreen(@Nullable Screen parent) {
        super(Component.translatable("gui.spworldspay.gradient.title"));
        this.parent = parent;
    }

    @Override
    protected void build(FlowLayout rootComponent) {
        this.root = rootComponent;
        rootComponent.horizontalAlignment(HorizontalAlignment.CENTER)
                .verticalAlignment(VerticalAlignment.CENTER)
                .surface(EssentialColors.screenSurface());

        int panelWidth = Math.clamp(this.width - 60, 300, 520);
        int panelHeight = Math.clamp(this.height - 40, 220, 420);
        int bodyHeight = Math.max(48, panelHeight - 22 - 20 - 36 - 18 - 18);

        FlowLayout panel = UIContainers.verticalFlow(Sizing.fixed(panelWidth), Sizing.fixed(panelHeight));
        panel.surface(EssentialColors.panelSurface(6)).padding(Insets.of(12, 10, 12, 12));
        panel.gap(6).verticalAlignment(VerticalAlignment.TOP);

        panel.child(header())
                .child(new Preview(Sizing.fill(100), Sizing.fixed(36)))
                .child(body(panelWidth, bodyHeight))
                .child(footer());

        rootComponent.child(panel);
    }

    private UIComponent header() {
        FlowLayout header = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
        header.verticalAlignment(VerticalAlignment.CENTER);

        header.child(UIComponents.label(Icons.with(Icons.PALETTE, Component.translatable("gui.spworldspay.gradient.title")))
                .color(Color.ofArgb(EssentialColors.screenTitle()))
                .shadow(EssentialColors.textShadow()));

        return header;
    }

    private UIComponent body(int panelWidth, int bodyHeight) {
        FlowLayout content = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
        content.gap(2).padding(Insets.of(0, 0, 2, 2));

        content.child(label("gui.spworldspay.gradient.stops", EssentialColors.tabTextSelected(), true));
        content.child(this.addRow());

        this.stops = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
        this.stops.gap(3);
        content.child(this.stops);
        this.rebuildStops();

        content.child(label("gui.spworldspay.gradient.presets", EssentialColors.tabTextSelected(), true));
        content.child(this.presets());

        content.child(label("gui.spworldspay.gradient.text_color", EssentialColors.tabTextSelected(), true));

        FlowLayout textRow = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
        textRow.verticalAlignment(VerticalAlignment.CENTER);
        textRow.gap(4);
        ColorSwatch textSwatch = new ColorSwatch(EssentialColors::gradientTextColor,
                () -> this.openPicker(EssentialColors::gradientTextColor,
                        value -> SPWorldsPayConfig.get().gradientTextColor = EssentialColors.formatColor(value)));
        textSwatch.tooltip(Component.translatable("gui.spworldspay.gradient.change_color"));
        textRow.child(textSwatch);
        textRow.child(this.colorField(() -> SPWorldsPayConfig.get().gradientTextColor,
                value -> SPWorldsPayConfig.get().gradientTextColor = value));
        content.child(textRow);

        return new EssentialScrollContainer(ScrollContainer.ScrollDirection.VERTICAL,
                Sizing.fixed(panelWidth - 24), Sizing.fixed(bodyHeight), content);
    }

    private UIComponent addRow() {
        EssentialButton add = new EssentialButton(EssentialButton.Style.NEUTRAL,
                Icons.with(Icons.PLUS, Component.translatable("gui.spworldspay.gradient.add")),
                pressed -> this.addStop());
        add.sizing(Sizing.fixed(140), Sizing.fixed(16));

        FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
        row.verticalAlignment(VerticalAlignment.CENTER).margins(Insets.top(2));
        row.child(add);

        return row;
    }

    private UIComponent presets() {
        FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
        row.gap(4).verticalAlignment(VerticalAlignment.CENTER);

        row.child(this.preset("sunset", List.of(
                new SPWorldsPayConfig.GradientStop("#1B2A4A", 0F),
                new SPWorldsPayConfig.GradientStop("#6A2C70", 0.55F),
                new SPWorldsPayConfig.GradientStop("#B83B5E", 1F))));
        row.child(this.preset("ocean", List.of(
                new SPWorldsPayConfig.GradientStop("#0B2A4A", 0F),
                new SPWorldsPayConfig.GradientStop("#1F6F8B", 0.5F),
                new SPWorldsPayConfig.GradientStop("#8FD3C7", 1F))));
        row.child(this.preset("night", List.of(
                new SPWorldsPayConfig.GradientStop("#0B0B12", 0F),
                new SPWorldsPayConfig.GradientStop("#2B1B4A", 1F))));

        return row;
    }

    private UIComponent preset(String key, List<SPWorldsPayConfig.GradientStop> stops) {
        EssentialButton button = new EssentialButton(EssentialButton.Style.NEUTRAL,
                Component.translatable("gui.spworldspay.gradient.preset." + key),
                pressed -> {
                    SPWorldsPayConfig config = SPWorldsPayConfig.get();
                    config.gradientStops = new ArrayList<>(stops);
                    SPWorldsPayConfig.HANDLER.save();
                    this.rebuildStops();
                });
        button.sizing(Sizing.fixed(72), Sizing.fixed(16));

        return button;
    }

    private UIComponent footer() {
        FlowLayout footer = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
        footer.verticalAlignment(VerticalAlignment.CENTER);

        footer.child(UIComponents.label(Component.translatable("gui.spworldspay.gradient.footer"))
                .color(Color.ofArgb(EssentialColors.cardBalance()))
                .shadow(EssentialColors.textShadow()));
        footer.child(spacer());

        EssentialButton done = new EssentialButton(EssentialButton.Style.NEUTRAL,
                Component.translatable("gui.spworldspay.button.done"), pressed -> this.onClose());
        done.sizing(Sizing.fixed(70), Sizing.fixed(18));
        footer.child(done);

        return footer;
    }

    /** Puts a row into the list for every colour of the gradient. */
    private void rebuildStops() {
        FlowLayout list = this.stops;

        if (list == null) {
            return;
        }

        list.clearChildren();

        for (SPWorldsPayConfig.GradientStop stop : this.editableStops()) {
            FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
            row.gap(4).verticalAlignment(VerticalAlignment.CENTER);

            ColorSwatch swatch = new ColorSwatch(() -> EssentialColors.parseColor(stop.color, 0xFFFFFFFF),
                    () -> this.openPicker(() -> EssentialColors.parseColor(stop.color, 0xFFFFFFFF),
                            value -> stop.color = EssentialColors.formatColor(value)));
            swatch.tooltip(Component.translatable("gui.spworldspay.gradient.change_color"));
            row.child(swatch);
            row.child(this.colorField(() -> stop.color, value -> stop.color = value));

            SettingSlider position = new SettingSlider(0, 100, 1, stop.position * 100,
                    value -> Component.literal(Math.round(value) + "%"),
                    value -> stop.position = (float) (value / 100),
                    this::save);
            row.child(position);

            TransparentButton remove = new TransparentButton(Component.literal(Icons.TRASH),
                    EssentialColors.error(), EssentialColors.tabTextHovered(), EssentialColors.tabTextSelected(),
                    pressed -> this.removeStop(stop));
            remove.shadow(EssentialColors.textShadow());
            row.child(remove);

            list.child(row);
        }
    }

    /** The stops as a mutable list; repaired if the config came back with too few. */
    private List<SPWorldsPayConfig.GradientStop> editableStops() {
        SPWorldsPayConfig config = SPWorldsPayConfig.get();

        if (config.gradientStops == null) {
            config.gradientStops = new ArrayList<>();
        }

        if (config.gradientStops.size() < MIN_STOPS) {
            config.gradientStops.add(new SPWorldsPayConfig.GradientStop("#B83B5E", 1F));
        }

        return config.gradientStops;
    }

    /**
     * Adds a colour in the middle of the widest gap, so it is visible at once rather than landing on
     * top of another one.
     */
    private void addStop() {
        List<SPWorldsPayConfig.GradientStop> stops = this.editableStops();

        if (stops.size() >= MAX_STOPS) {
            return;
        }

        List<SPWorldsPayConfig.GradientStop> sorted = new ArrayList<>(stops);
        sorted.sort((a, b) -> Float.compare(a.position, b.position));

        float gapFrom = 0;
        float gapTo = 1;
        float widest = -1;

        for (int i = 1; i < sorted.size(); i++) {
            float gap = sorted.get(i).position - sorted.get(i - 1).position;

            if (gap > widest) {
                widest = gap;
                gapFrom = sorted.get(i - 1).position;
                gapTo = sorted.get(i).position;
            }
        }

        float position = (gapFrom + gapTo) / 2;
        int color = EssentialColors.gradientAt(position);
        stops.add(new SPWorldsPayConfig.GradientStop(EssentialColors.formatColor(color), position));
        this.save();
        this.rebuildStops();
    }

    private void removeStop(SPWorldsPayConfig.GradientStop stop) {
        List<SPWorldsPayConfig.GradientStop> stops = this.editableStops();

        if (stops.size() <= MIN_STOPS) {
            return;
        }

        stops.remove(stop);
        this.save();
        this.rebuildStops();
    }

    private EssentialTextBox colorField(Supplier<String> getter, Consumer<String> setter) {
        EssentialTextBox field = new EssentialTextBox(Sizing.fixed(74), Component.literal("#RRGGBB"));
        field.textBox.margins(Insets.of(5, 5, 7, 7));
        field.textBox.setMaxLength(7);
        field.textBox.setFilter(value -> value.length() <= 7 && value.chars()
                .allMatch(c -> c == '#' || Character.digit(c, 16) >= 0));
        field.textBox.text(getter.get());
        field.textBox.onChanged().subscribe(value -> {
            if (EssentialColors.isHexColor(value)) {
                setter.accept(value.startsWith("#") ? value : "#" + value);
                this.save();
            }
        });

        return field;
    }

    private void save() {
        SPWorldsPayConfig.HANDLER.save();
    }

    /**
     * The colour picker: three sliders for red, green and blue, a little palette of ready colours
     * and a big swatch that shows the result. Every change is applied and saved at once, so the
     * gradient behind the picker redraws while it is being dragged.
     */
    private void openPicker(Supplier<Integer> current, IntConsumer apply) {
        FlowLayout root = this.root;

        if (root == null) {
            return;
        }

        AtomicReference<OverlayContainer<UIComponent>> overlayRef = new AtomicReference<>();

        FlowLayout panel = UIContainers.verticalFlow(Sizing.fixed(244), Sizing.content());
        panel.surface(EssentialColors.panelSurface(6)).padding(Insets.of(10, 10, 10, 10));
        panel.gap(4);

        panel.child(label("gui.spworldspay.gradient.pick_color", EssentialColors.tabTextSelected(), true));
        panel.child(new BigSwatch(current));

        int color = current.get();
        int[] rgb = {(color >> 16) & 255, (color >> 8) & 255, color & 255};

        panel.child(this.channel("R", rgb[0], value -> {
            rgb[0] = value;
            apply.accept(argb(rgb));
        }));
        panel.child(this.channel("G", rgb[1], value -> {
            rgb[1] = value;
            apply.accept(argb(rgb));
        }));
        panel.child(this.channel("B", rgb[2], value -> {
            rgb[2] = value;
            apply.accept(argb(rgb));
        }));

        panel.child(label("gui.spworldspay.gradient.palette", EssentialColors.tabTextSelected(), true));

        FlowLayout palette = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
        palette.gap(2);

        for (int preset : PALETTE) {
            palette.child(new ColorSwatch(() -> preset, () -> {
                apply.accept(preset);
                this.save();

                OverlayContainer<UIComponent> overlay = overlayRef.get();
                if (overlay != null) {
                    overlay.remove();
                }

                // Opened again so the sliders show the preset's channels rather than the old ones.
                this.openPicker(current, apply);
            }));
        }

        panel.child(palette);

        FlowLayout actions = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
        actions.horizontalAlignment(HorizontalAlignment.RIGHT);

        EssentialButton done = new EssentialButton(EssentialButton.Style.NEUTRAL,
                Component.translatable("gui.spworldspay.button.done"), pressed -> {
                    OverlayContainer<UIComponent> overlay = overlayRef.get();
                    if (overlay != null) {
                        overlay.remove();
                    }
                });
        done.sizing(Sizing.fixed(70), Sizing.fixed(18));
        actions.child(done);
        panel.child(actions);

        FlowLayout layer = UIContainers.verticalFlow(Sizing.fill(100), Sizing.fill(100));
        layer.horizontalAlignment(HorizontalAlignment.CENTER).verticalAlignment(VerticalAlignment.CENTER);
        layer.child(panel);

        OverlayContainer<UIComponent> overlay = UIContainers.overlay(layer);
        overlay.closeOnClick(true);
        overlay.surface(Surface.BLANK);
        overlayRef.set(overlay);
        root.child(overlay);
    }

    /** One row of the picker: a channel letter and its 0–255 slider. */
    private UIComponent channel(String name, int value, IntConsumer set) {
        FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
        row.verticalAlignment(VerticalAlignment.CENTER);
        row.gap(4);

        row.child(UIComponents.label(Component.literal(name))
                .color(Color.ofArgb(EssentialColors.modalText()))
                .shadow(EssentialColors.textShadow())
                .horizontalSizing(Sizing.fixed(10)));

        SettingSlider slider = new SettingSlider(0, 255, 1, value,
                channel -> Component.literal(String.valueOf(Math.round(channel))),
                channel -> set.accept((int) Math.round(channel)),
                this::save);
        row.child(slider);

        return row;
    }

    private static int argb(int[] rgb) {
        return 0xFF000000 | (rgb[0] << 16) | (rgb[1] << 8) | rgb[2];
    }

    @Override
    public void onClose() {
        SPWorldsPayConfig.HANDLER.save();

        if (this.parent instanceof SettingsScreen settings) {
            settings.gradientChanged();
        }

        Minecraft.getInstance().setScreen(this.parent);
    }

    private static UIComponent label(String key, int color, boolean bold) {
        Component text = Component.translatable(key);

        if (bold) {
            text = text.copy().withStyle(net.minecraft.ChatFormatting.BOLD);
        }

        return UIComponents.label(text)
                .color(Color.ofArgb(color))
                .shadow(EssentialColors.textShadow())
                .margins(Insets.top(3));
    }

    private static SpacerComponent spacer() {
        SpacerComponent spacer = UIComponents.spacer();
        spacer.verticalSizing(Sizing.fixed(0));

        return spacer;
    }

    /** A colour square showing what the field next to it currently holds; a click opens the picker. */
    private static final class ColorSwatch extends BaseUIComponent {
        private final Supplier<Integer> color;
        private final @Nullable Runnable onClick;

        ColorSwatch(Supplier<Integer> color) {
            this(color, null);
        }

        ColorSwatch(Supplier<Integer> color, @Nullable Runnable onClick) {
            this.color = color;
            this.onClick = onClick;
            this.sizing(Sizing.fixed(18), Sizing.fixed(14));

            if (onClick != null) {
                this.cursorStyle(CursorStyle.HAND);
            }
        }

        @Override
        public boolean canFocus(UIComponent.FocusSource source) {
            return this.onClick != null;
        }

        @Override
        public boolean onMouseDown(MouseButtonEvent click, boolean doubled) {
            if (this.onClick != null && click.button() == 0) {
                this.onClick.run();
                return true;
            }

            return super.onMouseDown(click, doubled);
        }

        @Override
        public void draw(OwoUIGraphics graphics, int mouseX, int mouseY, float partialTicks, float delta) {
            Shapes.rounded(graphics, this.x(), this.y(), this.width, this.height, 3, this.color.get());
            Shapes.roundedOutline(graphics, this.x(), this.y(), this.width, this.height, 3,
                    EssentialColors.modalOutline());
        }
    }

    /** The big swatch in the picker that shows the colour being mixed. */
    private static final class BigSwatch extends BaseUIComponent {
        private final Supplier<Integer> color;

        BigSwatch(Supplier<Integer> color) {
            this.color = color;
            this.sizing(Sizing.fill(100), Sizing.fixed(24));
        }

        @Override
        public void draw(OwoUIGraphics graphics, int mouseX, int mouseY, float partialTicks, float delta) {
            Shapes.rounded(graphics, this.x(), this.y(), this.width, this.height, 4, this.color.get());
            Shapes.roundedOutline(graphics, this.x(), this.y(), this.width, this.height, 4,
                    EssentialColors.modalOutline());
        }
    }

    /** The live panel at the top: the gradient as it is now, with sample text on it. */
    private static final class Preview extends BaseUIComponent {
        Preview(Sizing horizontal, Sizing vertical) {
            this.sizing(horizontal, vertical);
        }

        @Override
        public void draw(OwoUIGraphics graphics, int mouseX, int mouseY, float partialTicks, float delta) {
            EssentialColors.fillPanel(graphics, this.x(), this.y(), this.width, this.height, 5);
            Shapes.roundedOutline(graphics, this.x(), this.y(), this.width, this.height, 5,
                    EssentialColors.modalOutline());

            Font font = Minecraft.getInstance().font;
            Component sample = Component.translatable("gui.spworldspay.gradient.preview_text");
            int y = this.y() + this.height / 2 - 4;
            graphics.drawString(font, sample, this.x() + 10, y,
                    EssentialColors.modalText(), EssentialColors.textShadow());
        }
    }
}
