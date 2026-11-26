package ru.foxanto.spwallet.gui.component;

import io.wispforest.owo.ui.base.BaseUIComponent;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.OwoUIGraphics;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.jetbrains.annotations.Nullable;
import ru.foxanto.spwallet.connect.ConnectDto;
import ru.foxanto.spwallet.connect.OrgIcons;
import ru.foxanto.spwallet.connect.SPConnect;
import ru.foxanto.spwallet.gui.EssentialColors;
import ru.foxanto.spwallet.gui.Icons;
import ru.foxanto.spwallet.gui.Shapes;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * «Место встречи» над формой вызова: свои координаты или зона SPTour. Если игрок стоит в зоне, она
 * выбрана сама («Вы в зоне …»); иначе по умолчанию — свои координаты. Щелчок раскрывает список зон
 * сервера с поиском, ближние сверху, со значками и расстоянием.
 */
public class MeetingPlace extends FlowLayout {
    private static final int SHOWN = 6;

    private List<ConnectDto.Zone> zones = List.of();
    private @Nullable ConnectDto.Zone selected;
    private boolean open;
    private boolean touched;
    private @Nullable EssentialTextBox search;

    public MeetingPlace() {
        super(Sizing.fill(100), Sizing.content(), Algorithm.VERTICAL);
        this.gap(3);
    }

    /** The zone picked, or null for «мои координаты». */
    public @Nullable Integer zoneId() {
        return this.selected == null ? null : this.selected.id();
    }

    public void load(ConnectDto.ServerInfo server) {
        SPConnect.zones(server).whenComplete((list, error) -> Minecraft.getInstance().execute(() -> {
            this.zones = error == null && list != null ? list : List.of();
            if (!this.touched) this.selected = this.zoneHere();
            this.rebuild();
        }));
    }

    /** The zone the player stands in now, in their dimension. */
    private @Nullable ConnectDto.Zone zoneHere() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return null;
        String dimension = player.level().dimension().identifier().toString();
        return this.zones.stream()
                .filter(z -> z.area() != null && dimension.equals(z.dimension()) && z.area().contains(player.getX(), player.getZ()))
                .findFirst().orElse(null);
    }

    private void rebuild() {
        String typed = this.search == null ? "" : this.search.value();
        this.clearChildren();

        if (this.zones.isEmpty()) {
            // Без зон выбирать нечего: встреча по координатам, как и раньше.
            return;
        }

        ConnectDto.Zone here = this.zoneHere();
        Component hint = this.selected == null
                ? Component.translatable("gui.spwallet.place.mine")
                : Component.literal(this.selected.name());
        Component sub = this.selected == null
                ? Component.translatable("gui.spwallet.place.mine_sub")
                : this.selected == here
                        ? Component.translatable("gui.spwallet.place.inside")
                        : Component.translatable("gui.spwallet.place.distance", distanceText(this.selected));

        this.child(CallList.label(Component.translatable("gui.spwallet.place.title"), EssentialColors.tabText()));
        this.child(new Option(this.selected, hint, sub, true, () -> {
            this.open = !this.open;
            this.rebuild();
        }));

        if (!this.open) return;

        this.search = new EssentialTextBox(Sizing.fill(100), Component.translatable("gui.spwallet.place.search"));
        this.search.textBox.text(typed);
        this.search.textBox.onChanged().subscribe(value -> this.fillList());
        this.child(this.search);
        this.list = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
        this.list.gap(2);
        this.child(this.list);
        this.fillList();
    }

    private @Nullable FlowLayout list;

    private void fillList() {
        if (this.list == null) return;
        this.list.clearChildren();
        String query = this.search == null ? "" : this.search.value().trim().toLowerCase(Locale.ROOT);

        this.list.child(new Option(null, Component.translatable("gui.spwallet.place.mine"),
                Component.translatable("gui.spwallet.place.mine_sub"), false, () -> this.pick(null)));

        List<ConnectDto.Zone> sorted = new ArrayList<>(this.zones);
        sorted.sort(Comparator.comparingDouble(this::distance));
        int shown = 0;
        for (ConnectDto.Zone zone : sorted) {
            if (!query.isEmpty() && !zone.name().toLowerCase(Locale.ROOT).contains(query)) continue;
            if (shown++ >= SHOWN) break;
            this.list.child(new Option(zone, Component.literal(zone.name()),
                    Component.translatable("gui.spwallet.place.distance", distanceText(zone)), false, () -> this.pick(zone)));
        }
        if (shown == 0 && !query.isEmpty()) {
            this.list.child(CallList.text(Component.translatable("gui.spwallet.place.nothing"), EssentialColors.cardBalance()));
        }
    }

    private void pick(@Nullable ConnectDto.Zone zone) {
        this.selected = zone;
        this.touched = true;
        this.open = false;
        this.rebuild();
    }

    /** Blocks from the player to the zone's centre; another dimension counts as very far. */
    private double distance(ConnectDto.Zone zone) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return 0;
        String dimension = player.level().dimension().identifier().toString();
        if (!dimension.equals(zone.dimension())) return 1e9;
        return Math.hypot(player.getX() - zone.x(), player.getZ() - zone.z());
    }

    private static String format(double blocks) {
        if (blocks >= 1e9) return "?";
        return blocks < 1000 ? Math.round(blocks) + " м" : String.format(Locale.ROOT, "%.1f км", blocks / 1000);
    }

    private String distanceText(@Nullable ConnectDto.Zone zone) {
        return zone == null ? "" : format(this.distance(zone));
    }

    /** One choice: the zone's icon (or a pin for one's own coordinates), the name and a grey line. */
    private static final class Option extends FlowLayout {
        private final Runnable onPress;

        Option(@Nullable ConnectDto.Zone zone, Component title, Component sub, boolean current, Runnable onPress) {
            super(Sizing.fill(100), Sizing.content(), Algorithm.HORIZONTAL);
            this.onPress = onPress;
            this.gap(5).padding(Insets.of(3, 3, 4, 4)).verticalAlignment(VerticalAlignment.CENTER);
            this.child(new ZoneIcon(zone));
            LabelComponent name = CallList.label(title, EssentialColors.modalText());
            LabelComponent grey = CallList.label(sub, EssentialColors.cardBalance());
            FlowLayout texts = UIContainers.verticalFlow(Sizing.expand(), Sizing.content());
            texts.child(name).child(grey).gap(1);
            this.child(texts);
            if (current) this.child(CallList.label(Component.literal("▾"), EssentialColors.tabText()));
            this.surface(Surface.flat(EssentialColors.border()));
        }

        @Override
        public boolean onMouseDown(MouseButtonEvent click, boolean doubled) {
            this.onPress.run();
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            return true;
        }

        @Override
        public void draw(OwoUIGraphics context, int mouseX, int mouseY, float partialTicks, float delta) {
            this.surface(Surface.flat(this.hovered ? EssentialColors.rowHover() : EssentialColors.border()));
            super.draw(context, mouseX, mouseY, partialTicks, delta);
        }
    }

    /** A zone's icon from SPTour, a square of its colour until it comes, or a pin for coordinates. */
    private static final class ZoneIcon extends BaseUIComponent {
        private final @Nullable ConnectDto.Zone zone;

        ZoneIcon(@Nullable ConnectDto.Zone zone) {
            this.zone = zone;
            this.sizing(Sizing.fixed(14), Sizing.fixed(14));
        }

        @Override
        public void draw(OwoUIGraphics g, int mouseX, int mouseY, float partialTicks, float delta) {
            if (this.zone == null) {
                g.drawString(Minecraft.getInstance().font, Icons.PERSON, this.x + 3, this.y + 3, EssentialColors.tabText(), false);
                return;
            }
            if (OrgIcons.draw(g, this.zone.icon(), this.x, this.y, 14)) return;
            int color = 0xFF4FD1C5;
            try {
                color = 0xFF000000 | Integer.parseInt(this.zone.color().replace("#", ""), 16);
            } catch (RuntimeException ignored) {
                // the default teal stays
            }
            Shapes.rounded(g, this.x + 1, this.y + 1, 12, 12, 3, color);
        }

        @Override
        protected int determineHorizontalContentSize(Sizing sizing) {
            return 14;
        }

        @Override
        protected int determineVerticalContentSize(Sizing sizing) {
            return 14;
        }
    }
}
