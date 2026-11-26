package ru.foxanto.spwallet.config;

import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.component.SpacerComponent;
import io.wispforest.owo.ui.component.UIComponents;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.ScrollContainer;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.metadata.ModMetadata;
import net.fabricmc.loader.api.metadata.Person;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
import ru.foxanto.spwallet.SPWallet;
import ru.foxanto.spwallet.gui.EssentialColors;
import ru.foxanto.spwallet.gui.EssentialScreen;
import ru.foxanto.spwallet.gui.HudPositionScreen;
import ru.foxanto.spwallet.gui.Icons;
import ru.foxanto.spwallet.gui.Shapes;
import ru.foxanto.spwallet.gui.SoundPickerScreen;
import ru.foxanto.spwallet.gui.WalletScreen;
import ru.foxanto.spwallet.gui.component.EssentialButton;
import ru.foxanto.spwallet.gui.component.EssentialScrollContainer;
import ru.foxanto.spwallet.gui.component.EssentialTextBox;
import ru.foxanto.spwallet.gui.component.SettingDropdown;
import ru.foxanto.spwallet.gui.component.SettingSlider;
import ru.foxanto.spwallet.gui.component.SettingsGroupHeader;
import ru.foxanto.spwallet.gui.component.SettingsTab;
import ru.foxanto.spwallet.gui.component.SettingSwitch;
import ru.foxanto.spwallet.gui.component.TransparentButton;
import ru.foxanto.spwallet.gui.overlay.IncomingNotifications;
import ru.foxanto.spwallet.util.PaymentSound;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * The mod's own settings screen: a column of sections on the left, their groups and options on the
 * right, and a search box that looks through every option of every section by its words.
 *
 * <p>Each group is a card with its own icon and a chevron: clicking the bar folds the group away,
 * so a long section can be read a piece at a time. Every option has an icon, its name, an
 * explanation under it and its control on the right; a control that is one of a few values is a
 * dropdown rather than a row of arrows.
 *
 * <p>Changes are applied and written at once, except while a slider is being dragged: that writes
 * when the mouse is let go. Changing the theme or the GUI scale is put off to the next tick, since
 * rebuilding the screen inside a click would pull the tree from under the click.
 */
public class SettingsScreen extends EssentialScreen {
    /** The GUI scale the screen is laid out for, like the wallet. */
    private static final int SCREEN_GUI_SCALE = 2;
    /** Room the control column of a row may take; titles and descriptions lay themselves out around it. */
    private static final int CONTROL_WIDTH = 152;

    private static final String ISSUES_URL = "https://github.com/Foxanto/SPWallet/issues";

    /** The sections of the left column, in the order they are shown. */
    public enum Section {
        BEHAVIOUR("behaviour", "config.spwallet.group.behaviour", Icons.GEAR, null),
        INCOMING("incoming", "config.spwallet.group.incoming", Icons.BELL,
                "config.spwallet.group.incoming.description"),
        DISPLAY("display", "config.spwallet.group.display", Icons.DISPLAY, null),
        CONNECT("connect", "config.spwallet.group.connect", Icons.PHONE,
                "config.spwallet.group.connect.description"),
        ABOUT("about", "config.spwallet.category.about", Icons.INFO, null);

        private final String key;
        private final String titleKey;
        private final String icon;
        private final @Nullable String descriptionKey;

        Section(String key, String titleKey, String icon, @Nullable String descriptionKey) {
            this.key = key;
            this.titleKey = titleKey;
            this.icon = icon;
            this.descriptionKey = descriptionKey;
        }

        /** The short name the left column shows. */
        Component railTitle() {
            return Component.translatable("gui.spwallet.settings.section." + this.key);
        }

        Component title() {
            return Component.translatable(this.titleKey);
        }
    }

    /** A change a row makes, with the screen at hand for the ones that have to rebuild it. */
    @FunctionalInterface
    private interface Apply<T> {
        void apply(SettingsScreen screen, T value);
    }

    /** One setting: how it is drawn and how it matches what is typed into the search box. */
    private abstract static class Option {
        final String icon;
        final Component title;
        final @Nullable Component description;

        Option(String icon, Component title, @Nullable Component description) {
            this.icon = icon;
            this.title = title;
            this.description = description;
        }

        abstract @Nullable UIComponent control(SettingsScreen screen);

        /** Whether the row is shown at all, for the few that only make sense in some themes. */
        boolean visible() {
            return true;
        }

        /** Whether every word of {@code query} appears in the option, its group or its section. */
        boolean matches(String query, Section section, Group group) {
            String haystack = this.title.getString()
                    + " " + (this.description == null ? "" : this.description.getString())
                    + " " + group.title().getString()
                    + " " + section.title().getString();

            for (String word : query.split("\\s+")) {
                if (!word.isEmpty() && !haystack.toLowerCase(Locale.ROOT).contains(word)) {
                    return false;
                }
            }

            return true;
        }
    }

    /** An option shown only under a condition, such as the gradient editor in the gradient theme. */
    private static final class VisibleOnly extends Option {
        private final Option delegate;
        private final BooleanSupplier condition;

        VisibleOnly(Option delegate, BooleanSupplier condition) {
            super(delegate.icon, delegate.title, delegate.description);
            this.delegate = delegate;
            this.condition = condition;
        }

        @Override
        UIComponent control(SettingsScreen screen) {
            return this.delegate.control(screen);
        }

        @Override
        boolean visible() {
            return this.condition.getAsBoolean();
        }

        @Override
        boolean matches(String query, Section section, Group group) {
            return this.visible() && super.matches(query, section, group);
        }
    }

    private static final class ToggleOption extends Option {
        private final Supplier<Boolean> getter;
        private final Apply<Boolean> setter;

        ToggleOption(String icon, Component title, @Nullable Component description,
                     Supplier<Boolean> getter, Apply<Boolean> setter) {
            super(icon, title, description);
            this.getter = getter;
            this.setter = setter;
        }

        @Override
        UIComponent control(SettingsScreen screen) {
            return screen.toggleControl(this.getter, this.setter);
        }
    }

    private static final class SliderOption extends Option {
        private final double min;
        private final double max;
        private final double step;
        private final Supplier<Double> getter;
        private final Apply<Double> setter;
        private final Function<Double, Component> format;

        SliderOption(String icon, Component title, @Nullable Component description, double min, double max,
                     double step, Supplier<Double> getter, Apply<Double> setter,
                     Function<Double, Component> format) {
            super(icon, title, description);
            this.min = min;
            this.max = max;
            this.step = step;
            this.getter = getter;
            this.setter = setter;
            this.format = format;
        }

        @Override
        UIComponent control(SettingsScreen screen) {
            return screen.sliderControl(this.min, this.max, this.step, this.getter, this.setter, this.format);
        }
    }

    private static final class NumberOption extends Option {
        private final Supplier<Integer> getter;
        private final Apply<Integer> setter;

        NumberOption(String icon, Component title, @Nullable Component description,
                     Supplier<Integer> getter, Apply<Integer> setter) {
            super(icon, title, description);
            this.getter = getter;
            this.setter = setter;
        }

        @Override
        UIComponent control(SettingsScreen screen) {
            return screen.numberControl(this.getter, this.setter);
        }
    }

    private static final class DropdownOption<T> extends Option {
        private final List<T> values;
        private final Supplier<T> getter;
        private final Function<T, Component> label;
        private final Apply<T> setter;

        DropdownOption(String icon, Component title, @Nullable Component description, List<T> values,
                       Supplier<T> getter, Function<T, Component> label, Apply<T> setter) {
            super(icon, title, description);
            this.values = values;
            this.getter = getter;
            this.label = label;
            this.setter = setter;
        }

        @Override
        UIComponent control(SettingsScreen screen) {
            return screen.dropdownControl(this.values, this.getter, this.label, this.setter);
        }
    }

    private static final class ActionOption extends Option {
        private final String buttonKey;
        private final Consumer<SettingsScreen> action;

        ActionOption(String icon, Component title, @Nullable Component description,
                     String buttonKey, Consumer<SettingsScreen> action) {
            super(icon, title, description);
            this.buttonKey = buttonKey;
            this.action = action;
        }

        @Override
        UIComponent control(SettingsScreen screen) {
            return screen.actionControl(this.buttonKey, this.action);
        }
    }

    /** A row that only says something: a link or a name from the mod's metadata. */
    private static final class TextOption extends Option {
        private final String url;

        TextOption(String icon, Component title, @Nullable Component description, @Nullable String url) {
            super(icon, title, description);
            this.url = url;
        }

        @Override
        UIComponent control(SettingsScreen screen) {
            return this.url == null ? null : screen.linkControl(this.url);
        }
    }

    /** A named card of rows inside a section. */
    private record Group(String key, String icon, List<Option> options) {
        Component title() {
            return Component.translatable(this.key);
        }
    }

    private record Match(Section section, Group group, Option option) {}

    /** Every option of every section, built once the first screen asks for it. */
    private static @Nullable Map<Section, List<Group>> catalog;

    private static Map<Section, List<Group>> catalog() {
        if (catalog == null) {
            catalog = buildCatalog();
        }

        return catalog;
    }

    private static Map<Section, List<Group>> buildCatalog() {
        Map<Section, List<Group>> groups = new EnumMap<>(Section.class);

        groups.put(Section.BEHAVIOUR, List.of(
                new Group("gui.spwallet.settings.group.payments", Icons.CARD, List.of(
                        toggle("sign_payments", Icons.SEND, () -> config().signPayments,
                                (screen, value) -> config().signPayments = value),
                        toggle("player_transfers", Icons.PERSON, () -> config().playerTransfers,
                                (screen, value) -> config().playerTransfers = value),
                        toggle("qr_payments", Icons.QR, () -> config().qrPayments,
                                (screen, value) -> config().qrPayments = value),
                        number("confirm_transfer_above", Icons.CHECK, () -> config().confirmTransferAbove,
                                (screen, value) -> config().confirmTransferAbove = value))),
                new Group("gui.spwallet.settings.group.sounds", Icons.SOUND, List.of(
                        toggle("payment_sound", Icons.SOUND, () -> config().paymentSound,
                                (screen, value) -> config().paymentSound = value),
                        action(Icons.SOUND, "gui.spwallet.settings.sound",
                                "config.spwallet.option.payment_sound_choice.description",
                                "gui.spwallet.settings.choose",
                                screen -> Minecraft.getInstance().setScreen(
                                        new SoundPickerScreen(screen, PaymentSound.Slot.PAYMENT))),
                        slider(Icons.SOUND, "payment_sound_volume", 0, 1, 0.05,
                                () -> (double) config().paymentSoundVolume,
                                (screen, value) -> config().paymentSoundVolume = value.floatValue(),
                                value -> Component.literal(Math.round(value * 100) + "%")))),
                new Group("gui.spwallet.settings.group.wallet", Icons.WALLET, List.of(
                        toggle("capture_card_messages", Icons.CHAT, () -> config().captureCardMessages,
                                (screen, value) -> config().captureCardMessages = value),
                        toggle("force_gui_scale", Icons.DISPLAY, () -> config().forceGuiScale,
                                (screen, value) -> {
                                    config().forceGuiScale = value;
                                    screen.pending = () -> WalletScreen.applyGuiScale(
                                            value ? SCREEN_GUI_SCALE : screen.previousGuiScale);
                                }))),
                new Group("gui.spwallet.settings.group.updates", Icons.REFRESH, List.of(
                        toggle("auto_update", Icons.REFRESH, () -> config().autoUpdate,
                                (screen, value) -> config().autoUpdate = value)))));

        groups.put(Section.INCOMING, List.of(
                new Group("gui.spwallet.settings.group.notifications", Icons.BELL, List.of(
                        toggle("incoming_notifications", Icons.BELL, () -> config().incomingNotifications,
                                (screen, value) -> config().incomingNotifications = value),
                        slider(Icons.CLOCK, "incoming_check_seconds", 5, 60, 5,
                                () -> (double) config().incomingCheckSeconds,
                                (screen, value) -> config().incomingCheckSeconds = (int) Math.round(value),
                                value -> Component.translatable(
                                        "config.spwallet.option.incoming_check_seconds.value", Math.round(value))),
                        number("incoming_min_amount", Icons.PLUS, () -> config().incomingMinAmount,
                                (screen, value) -> config().incomingMinAmount = value),
                        toggle("incoming_to_chat", Icons.CHAT, () -> config().incomingToChat,
                                (screen, value) -> config().incomingToChat = value))),
                new Group("gui.spwallet.settings.group.quiet", Icons.MOON, List.of(
                        toggle("do_not_disturb", Icons.MOON, () -> config().doNotDisturb,
                                (screen, value) -> IncomingNotifications.doNotDisturb(value)))),
                new Group("gui.spwallet.settings.group.sounds", Icons.SOUND, List.of(
                        toggle("incoming_sound", Icons.SOUND, () -> config().incomingSound,
                                (screen, value) -> config().incomingSound = value),
                        action(Icons.SOUND, "gui.spwallet.settings.sound",
                                "config.spwallet.option.incoming_sound_choice.description",
                                "gui.spwallet.settings.choose",
                                screen -> Minecraft.getInstance().setScreen(
                                        new SoundPickerScreen(screen, PaymentSound.Slot.INCOMING)))))));

        groups.put(Section.DISPLAY, List.of(
                new Group("gui.spwallet.settings.group.appearance", Icons.PALETTE, List.of(
                        dropdown(Icons.PALETTE, "theme", List.of(Theme.values()), () -> config().theme, Theme::label,
                                (screen, value) -> {
                                    config().theme = value;
                                    screen.pending = screen::rebuild;
                                }),
                        new VisibleOnly(action(Icons.PALETTE, "gui.spwallet.settings.gradient",
                                "gui.spwallet.settings.gradient.description", "gui.spwallet.settings.choose",
                                screen -> Minecraft.getInstance().setScreen(new GradientScreen(screen))),
                                () -> config().theme == Theme.GRADIENT),
                        dropdown(Icons.CARD, "card_amount_format", List.of(AmountFormat.values()),
                                () -> config().cardAmountFormat, AmountFormat::label,
                                (screen, value) -> config().cardAmountFormat = value))),
                new Group("gui.spwallet.settings.group.hud", Icons.DISPLAY, List.of(
                        toggle("hud_enabled", Icons.DISPLAY, () -> config().hudEnabled,
                                (screen, value) -> config().hudEnabled = value),
                        action(Icons.DISPLAY, "config.spwallet.option.hud_position",
                                "config.spwallet.option.hud_position.description", "gui.spwallet.settings.open",
                                screen -> Minecraft.getInstance().setScreen(new HudPositionScreen(screen))))),
                new Group("gui.spwallet.settings.group.inventory", Icons.CHEST, List.of(
                        toggle("inventory_panel", Icons.CHEST, () -> config().inventoryPanel,
                                (screen, value) -> config().inventoryPanel = value),
                        dropdown(Icons.RIGHT, "inventory_panel_side", List.of(PanelSide.values()),
                                () -> config().inventoryPanelSide, PanelSide::label,
                                (screen, value) -> config().inventoryPanelSide = value))),
                new Group("gui.spwallet.settings.group.ore", Icons.ORE, List.of(
                        toggle("ore_counter", Icons.ORE, () -> config().oreCounter,
                                (screen, value) -> config().oreCounter = value),
                        dropdown(Icons.ORE, "ore_amount_format", List.of(AmountFormat.values()),
                                () -> config().oreAmountFormat, AmountFormat::label,
                                (screen, value) -> config().oreAmountFormat = value),
                        toggle("ore_tooltip", Icons.INFO, () -> config().oreTooltip,
                                (screen, value) -> config().oreTooltip = value),
                        toggle("ore_panel_hide_empty", Icons.ORE, () -> config().orePanelHideEmpty,
                                (screen, value) -> config().orePanelHideEmpty = value),
                        dropdown(Icons.RIGHT, "ore_panel_side", List.of(PanelSide.values()),
                                () -> config().orePanelSide, PanelSide::label,
                                (screen, value) -> config().orePanelSide = value)))));

        groups.put(Section.CONNECT, List.of(
                new Group("gui.spwallet.settings.group.connect", Icons.PHONE, List.of(
                        toggle("connect_enabled", Icons.PHONE, () -> config().connectEnabled,
                                (screen, value) -> config().connectEnabled = value),
                        toggle("connect_toasts", Icons.CHAT, () -> config().connectToasts,
                                (screen, value) -> config().connectToasts = value),
                        toggle("connect_sound", Icons.SOUND, () -> config().connectSound,
                                (screen, value) -> config().connectSound = value)))));

        groups.put(Section.ABOUT, aboutGroups());
        return groups;
    }

    private static List<Group> aboutGroups() {
        ModMetadata meta = FabricLoader.getInstance().getModContainer(SPWallet.MOD_ID).orElseThrow().getMetadata();
        List<Group> groups = new ArrayList<>();

        groups.add(new Group("gui.spwallet.settings.group.mod", Icons.INFO, List.of(text(Icons.INFO,
                Component.literal(meta.getName() + " " + meta.getVersion().getFriendlyString()),
                Component.translatable("modmenu.descriptionTranslation." + SPWallet.MOD_ID), null))));

        List<Option> links = new ArrayList<>();
        meta.getContact().asMap().forEach((type, url) -> links.add(link(Icons.SEND,
                Component.translatable("config.spwallet.about.contact." + type), url)));
        links.add(link(Icons.SEND, Component.translatable("config.spwallet.about.contact.issues"), ISSUES_URL));
        groups.add(new Group("gui.spwallet.settings.group.links", Icons.SEND, links));

        List<Option> authors = new ArrayList<>();
        addPeople(authors, meta.getAuthors());
        if (!authors.isEmpty()) {
            groups.add(new Group("config.spwallet.about.group.authors", Icons.PERSON, authors));
        }

        List<Option> contributors = new ArrayList<>();
        addPeople(contributors, meta.getContributors());
        if (!contributors.isEmpty()) {
            groups.add(new Group("config.spwallet.about.group.contributors", Icons.PERSON, contributors));
        }

        if (!meta.getLicense().isEmpty()) {
            groups.add(new Group("gui.spwallet.settings.group.license", Icons.INFO, List.of(text(Icons.INFO,
                    Component.translatable("config.spwallet.about.license", String.join(", ", meta.getLicense())),
                    null, null))));
        }

        return groups;
    }

    private static void addPeople(List<Option> into, Collection<Person> people) {
        for (Person person : people) {
            Component name = personLabel(person);
            Map<String, String> contacts = person.getContact().asMap();

            if (contacts.isEmpty()) {
                into.add(text(Icons.PERSON, name, null, null));
                continue;
            }

            contacts.forEach((type, url) -> into.add(link(Icons.PERSON, name.copy()
                    .append(Component.literal(" · ").withStyle(ChatFormatting.GRAY))
                    .append(Component.translatable("config.spwallet.about.contact." + type)), url)));
        }
    }

    /** "Name (Role)" from the metadata as a name and a greyed-out, translated role. */
    private static Component personLabel(Person person) {
        String raw = person.getName();
        int open = raw.indexOf('(');

        if (open < 0 || !raw.endsWith(")")) {
            return Component.literal(raw);
        }

        String name = raw.substring(0, open).trim();
        String role = raw.substring(open + 1, raw.length() - 1).trim();
        String roleKey = "config.spwallet.about.role." + role.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "_").replaceAll("^_|_$", "");

        return Component.literal(name).append(Component.literal(" — ").withStyle(ChatFormatting.GRAY))
                .append(Component.translatableWithFallback(roleKey, role).withStyle(ChatFormatting.GRAY));
    }

    private static Option toggle(String key, String icon, Supplier<Boolean> getter, Apply<Boolean> setter) {
        return new ToggleOption(icon, optionTitle(key), optionDescription(key), getter, setter);
    }

    private static Option slider(String icon, String key, double min, double max, double step,
                                 Supplier<Double> getter, Apply<Double> setter,
                                 Function<Double, Component> format) {
        return new SliderOption(icon, optionTitle(key), optionDescription(key), min, max, step,
                getter, setter, format);
    }

    private static Option number(String key, String icon, Supplier<Integer> getter, Apply<Integer> setter) {
        return new NumberOption(icon, optionTitle(key), optionDescription(key), getter, setter);
    }

    private static <T> Option dropdown(String icon, String key, List<T> values, Supplier<T> getter,
                                       Function<T, Component> label, Apply<T> setter) {
        return new DropdownOption<>(icon, optionTitle(key), optionDescription(key), values, getter, label, setter);
    }

    private static Option action(String icon, String titleKey, String descriptionKey, String buttonKey,
                                 Consumer<SettingsScreen> action) {
        return new ActionOption(icon, Component.translatable(titleKey), Component.translatable(descriptionKey),
                buttonKey, action);
    }

    private static Option text(String icon, Component title, @Nullable Component description, @Nullable String url) {
        return new TextOption(icon, title, description, url);
    }

    private static Option link(String icon, Component title, String url) {
        return new TextOption(icon, title, Component.literal(url), url);
    }

    private static Component optionTitle(String key) {
        return Component.translatable("config.spwallet.option." + key);
    }

    private static Component optionDescription(String key) {
        return Component.translatable("config.spwallet.option." + key + ".description");
    }

    private static SPWalletConfig config() {
        return SPWalletConfig.get();
    }

    // --- The screen ---------------------------------------------------------------------------

    private final @Nullable Screen parent;
    /** The scale the player had before this screen forced its own; restored on close. */
    private final int previousGuiScale;
    private Section section;
    private String query = "";
    /** Work for the next tick: changing the scale or rebuilding is not safe inside a click. */
    private @Nullable Runnable pending;

    private final List<SettingsTab> tabs = new ArrayList<>();
    private @Nullable FlowLayout root;
    private @Nullable FlowLayout sectionContent;
    private @Nullable EssentialScrollContainer scroll;
    private @Nullable EssentialTextBox searchBox;
    /** Groups folded away, by section and group key. Kept while the game runs, like a real menu. */
    private static final Set<String> COLLAPSED = new HashSet<>();

    private int titleWidth;
    private int descriptionWidth;

    public static Screen create(Screen parent) {
        return new SettingsScreen(parent);
    }

    public SettingsScreen(@Nullable Screen parent) {
        this(parent, Section.BEHAVIOUR);
    }

    public SettingsScreen(@Nullable Screen parent, Section section) {
        this(parent, section, Minecraft.getInstance().options.guiScale().get());
    }

    /** Rebuilds the screen in another theme or at another scale without re-reading the old one. */
    private SettingsScreen(@Nullable Screen parent, Section section, int previousGuiScale) {
        super(Component.translatable("gui.spwallet.settings.title"));

        this.parent = parent;
        this.section = section;
        this.previousGuiScale = previousGuiScale;
    }

    /** The GUI scale that was active before this screen forced its own. */
    public int previousGuiScale() {
        return this.previousGuiScale;
    }

    /** The gradient editor changed the colours; the screen has to be built again to show them. */
    public void gradientChanged() {
        this.pending = this::rebuild;
    }

    @Override
    public void added() {
        super.added();

        if (SPWalletConfig.get().forceGuiScale) {
            WalletScreen.applyGuiScale(SCREEN_GUI_SCALE);
        }
    }

    @Override
    public void tick() {
        super.tick();

        Runnable action = this.pending;

        if (action != null) {
            this.pending = null;
            action.run();
        }
    }

    @Override
    public void onClose() {
        SPWalletConfig.HANDLER.save();

        if (SPWalletConfig.get().forceGuiScale) {
            WalletScreen.applyGuiScale(this.previousGuiScale);
        }

        Minecraft.getInstance().setScreen(this.parent);
    }

    @Override
    public boolean keyPressed(KeyEvent input) {
        // The first Escape empties the search box; the next one closes the screen.
        if (input.key() == GLFW.GLFW_KEY_ESCAPE && !this.query.isEmpty()) {
            this.clearSearch();
            return true;
        }

        return super.keyPressed(input);
    }

    @Override
    protected void build(FlowLayout rootComponent) {
        this.root = rootComponent;
        rootComponent.horizontalAlignment(HorizontalAlignment.CENTER)
                .verticalAlignment(VerticalAlignment.CENTER)
                .surface(Surface.flat(EssentialColors.screenDim()));

        int panelWidth = Math.clamp(this.width - 36, 300, 680);
        int panelHeight = Math.clamp(this.height - 36, 180, 460);
        int railWidth = Math.clamp(panelWidth / 4, 92, 136);
        int bodyWidth = panelWidth - 24;
        int contentWidth = bodyWidth - railWidth - 8;

        // The scrollbar takes 3 pixels and the section has a 2 pixel padding on both sides.
        int rowWidth = contentWidth - 3 - 4;
        this.titleWidth = Math.max(60, rowWidth - CONTROL_WIDTH - 10);
        this.descriptionWidth = Math.max(80, rowWidth - 6);

        // Header, footer and the two gaps between the panel's parts, so the body gets the rest.
        int bodyHeight = Math.max(48, panelHeight - 22 - 20 - 18 - 12);

        FlowLayout panel = UIContainers.verticalFlow(Sizing.fixed(panelWidth), Sizing.fixed(panelHeight));
        panel.surface(panelSurface()).padding(Insets.of(12, 10, 12, 12));
        panel.gap(6).verticalAlignment(VerticalAlignment.TOP);

        panel.child(header(panelWidth)).child(body(railWidth, contentWidth, bodyHeight)).child(footer());

        rootComponent.child(panel);
    }

    private UIComponent header(int panelWidth) {
        FlowLayout header = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        header.verticalAlignment(VerticalAlignment.CENTER);
        header.gap(4);

        header.child(UIComponents.label(Icons.with(Icons.GEAR, Component.translatable("gui.spwallet.settings.title")))
                .color(Color.ofArgb(EssentialColors.screenTitle()))
                .shadow(EssentialColors.textShadow()));

        header.child(spacer());

        int searchWidth = Math.clamp(panelWidth / 4, 90, 120);
        this.searchBox = new EssentialTextBox(Sizing.fixed(searchWidth),
                Component.translatable("gui.spwallet.settings.search"));
        // A search field is a small thing next to the options: a lower box than the wallet's inputs.
        this.searchBox.textBox.margins(Insets.of(5, 5, 7, 7));
        this.searchBox.textBox.setMaxLength(40);
        this.searchBox.textBox.onChanged().subscribe(this::setQuery);

        header.child(UIComponents.label(Component.literal(Icons.SEARCH))
                .color(Color.ofArgb(EssentialColors.cardBalance()))
                .shadow(EssentialColors.textShadow()));
        header.child(this.searchBox);

        TransparentButton clear = new TransparentButton(Component.literal(Icons.CLOSE),
                EssentialColors.tabText(), EssentialColors.tabTextHovered(), EssentialColors.tabTextSelected(),
                pressed -> this.clearSearch());
        clear.shadow(EssentialColors.textShadow());
        clear.tooltip(Component.translatable("gui.spwallet.settings.clear"));
        header.child(clear);

        return header;
    }

    private UIComponent body(int railWidth, int contentWidth, int bodyHeight) {
        FlowLayout rail = UIContainers.verticalFlow(Sizing.fixed(railWidth), Sizing.content());
        rail.gap(2);

        this.tabs.clear();

        for (Section value : Section.values()) {
            SettingsTab tab = new SettingsTab(Icons.with(value.icon, value.railTitle()),
                    value == this.section, railWidth, pressed -> this.showSection(value));
            tab.tooltip(value.title());

            this.tabs.add(tab);
            rail.child(tab);
        }

        this.sectionContent = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
        this.sectionContent.padding(Insets.of(0, 0, 2, 2));
        this.sectionContent.gap(1);

        this.scroll = new EssentialScrollContainer(ScrollContainer.ScrollDirection.VERTICAL,
                Sizing.fixed(contentWidth), Sizing.fixed(bodyHeight), this.sectionContent);

        FlowLayout body = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(bodyHeight));
        body.child(rail).child(this.scroll).gap(8).verticalAlignment(VerticalAlignment.TOP);

        this.refreshTabs();
        this.refreshContent();
        return body;
    }

    private UIComponent footer() {
        FlowLayout footer = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
        footer.verticalAlignment(VerticalAlignment.CENTER);

        footer.child(UIComponents.label(Component.translatable("gui.spwallet.settings.saved"))
                .color(Color.ofArgb(EssentialColors.cardBalance()))
                .shadow(EssentialColors.textShadow()));
        footer.child(spacer());

        EssentialButton done = new EssentialButton(EssentialButton.Style.NEUTRAL,
                Component.translatable("gui.spwallet.button.done"), pressed -> this.onClose());
        done.sizing(Sizing.fixed(70), Sizing.fixed(18));
        footer.child(done);

        return footer;
    }

    /** Switches the open section, dropping whatever was typed into the search box. */
    private void showSection(Section section) {
        this.section = section;

        if (!this.query.isEmpty()) {
            this.query = "";

            if (this.searchBox != null) {
                this.searchBox.textBox.setValue("");
            }
        }

        this.refreshTabs();
        this.refreshContent();
    }

    private void setQuery(String query) {
        this.query = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        this.refreshTabs();
        this.refreshContent();
    }

    private void clearSearch() {
        if (this.searchBox != null) {
            this.searchBox.textBox.setValue("");
        }

        this.setQuery("");
    }

    private void refreshTabs() {
        boolean searching = !this.query.isEmpty();

        for (int i = 0; i < this.tabs.size(); i++) {
            this.tabs.get(i).selected(!searching && Section.values()[i] == this.section);
        }
    }

    /** Replaces what the right-hand pane shows: the open section, or the search results. */
    private void refreshContent() {
        FlowLayout content = this.sectionContent;

        if (content == null) {
            return;
        }

        content.clearChildren();

        if (this.query.isEmpty()) {
            this.showSectionContent(content);
        } else {
            this.showSearchResults(content);
        }
        if (this.scroll != null) {
            this.scroll.scrollTo(0);
        }
    }

    private void showSectionContent(FlowLayout content) {
        content.child(this.sectionHeading(this.section));

        for (Group group : catalog().getOrDefault(this.section, List.of())) {
            content.child(this.groupBlock(this.section, group));
        }
    }

    private void showSearchResults(FlowLayout content) {
        List<Match> matches = new ArrayList<>();

        for (Section value : Section.values()) {
            for (Group group : catalog().getOrDefault(value, List.of())) {
                for (Option option : group.options()) {
                    if (option.visible() && option.matches(this.query, value, group)) {
                        matches.add(new Match(value, group, option));
                    }
                }
            }
        }

        content.child(UIComponents.label(Icons.with(Icons.SEARCH,
                        Component.translatable("gui.spwallet.settings.search.results", matches.size())))
                .color(Color.ofArgb(EssentialColors.screenTitle()))
                .shadow(EssentialColors.textShadow())
                .margins(Insets.bottom(2)));

        if (matches.isEmpty()) {
            content.child(UIComponents.label(Component.translatable("gui.spwallet.settings.search.nothing"))
                    .color(Color.ofArgb(EssentialColors.tabText()))
                    .shadow(EssentialColors.textShadow())
                    .horizontalSizing(Sizing.fill(100)));
            return;
        }

        Section shownSection = null;
        Group shownGroup = null;

        for (Match match : matches) {
            if (match.section() != shownSection) {
                content.child(this.sectionHeading(match.section(), false));
                shownSection = match.section();
                shownGroup = null;
            }

            if (match.group() != shownGroup) {
                content.child(this.groupLabel(match.group()));
                shownGroup = match.group();
            }

            content.child(this.row(match.option(), match.option().control(this)));
        }
    }

    private UIComponent sectionHeading(Section section) {
        return this.sectionHeading(section, true);
    }

    private UIComponent sectionHeading(Section section, boolean withDescription) {
        FlowLayout heading = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
        heading.gap(2).margins(Insets.bottom(2));

        heading.child(UIComponents.label(Icons.with(section.icon, section.title()))
                .color(Color.ofArgb(EssentialColors.screenTitle()))
                .shadow(EssentialColors.textShadow()));

        if (withDescription && section.descriptionKey != null) {
            heading.child(UIComponents.label(Component.translatable(section.descriptionKey))
                    .color(Color.ofArgb(EssentialColors.tabText()))
                    .shadow(EssentialColors.textShadow())
                    .horizontalSizing(Sizing.fill(100)));
        }

        return heading;
    }

    private UIComponent groupLabel(Group group) {
        return UIComponents.label(Icons.with(group.icon(), group.title()))
                .color(Color.ofArgb(EssentialColors.tabTextSelected()))
                .shadow(EssentialColors.textShadow())
                .margins(Insets.of(8, 1, 2, 0));
    }

    private UIComponent groupBlock(Section section, Group group) {
        String key = section.name() + "/" + group.key();
        boolean open = !COLLAPSED.contains(key);

        FlowLayout rows = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
        rows.gap(0);

        boolean first = true;

        for (Option option : group.options()) {
            if (!option.visible()) {
                continue;
            }

            if (!first) {
                rows.child(divider());
            }

            rows.child(this.row(option, option.control(this)));
            first = false;
        }

        FlowLayout card = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
        card.surface(cardSurface()).padding(Insets.of(2, 4, 4, 4)).margins(Insets.bottom(4));

        SettingsGroupHeader header = new SettingsGroupHeader(Icons.with(group.icon(), group.title()), open,
                pressed -> {});
        header.onPress(pressed -> {
            boolean nowOpen = COLLAPSED.remove(key);

            if (!nowOpen) {
                COLLAPSED.add(key);
            }

            header.expanded(nowOpen);

            if (nowOpen) {
                card.child(rows);
            } else {
                card.removeChild(rows);
            }
        });

        card.child(header);

        if (open) {
            card.child(rows);
        }

        return card;
    }

    private UIComponent row(Option option, @Nullable UIComponent control) {
        FlowLayout row = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
        row.padding(Insets.of(4, 4, 4, 3));
        row.gap(1);

        FlowLayout head = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
        head.verticalAlignment(VerticalAlignment.CENTER);
        head.child(UIComponents.label(Icons.with(option.icon, option.title))
                .color(Color.ofArgb(EssentialColors.modalText()))
                .shadow(EssentialColors.textShadow())
                .maxWidth(this.titleWidth));

        if (control != null) {
            head.child(spacer()).child(control);
        }

        row.child(head);

        if (option.description != null) {
            row.child(UIComponents.label(option.description)
                    .color(Color.ofArgb(EssentialColors.tabText()))
                    .shadow(EssentialColors.textShadow())
                    .maxWidth(this.descriptionWidth));
        }

        return row;
    }

    private static UIComponent divider() {
        FlowLayout line = UIContainers.verticalFlow(Sizing.fill(100), Sizing.fixed(1));
        line.margins(Insets.of(1, 1, 5, 5));
        line.surface((context, component) -> context.fill(component.x(), component.y(),
                component.x() + component.width(), component.y() + 1, EssentialColors.modalOutline()));

        return line;
    }

    // --- Controls -----------------------------------------------------------------------------

    private UIComponent toggleControl(Supplier<Boolean> getter, Apply<Boolean> setter) {
        return new SettingSwitch(getter::get, value -> {
            setter.apply(this, value);
            this.changed();
        });
    }

    private UIComponent sliderControl(double min, double max, double step, Supplier<Double> getter,
                                      Apply<Double> setter, Function<Double, Component> format) {
        return new SettingSlider(min, max, step, getter.get(), format,
                value -> setter.apply(this, value), this::changed);
    }

    private UIComponent numberControl(Supplier<Integer> getter, Apply<Integer> setter) {
        EssentialTextBox box = new EssentialTextBox(Sizing.fixed(72), Component.empty());
        box.textBox.setMaxLength(6);
        box.textBox.setFilter(value -> value.length() <= 6 && value.chars().allMatch(Character::isDigit));
        box.textBox.text(String.valueOf(getter.get()));
        box.textBox.onChanged().subscribe(value -> {
            setter.apply(this, value.isEmpty() ? 0 : Integer.parseInt(value));
            this.changed();
        });

        return box;
    }

    private <T> UIComponent dropdownControl(List<T> values, Supplier<T> getter,
                                            Function<T, Component> label, Apply<T> setter) {
        return new SettingDropdown<>(Objects.requireNonNull(this.root), values, getter.get(), label, 124,
                value -> {
                    setter.apply(this, value);
                    this.changed();
                });
    }

    private UIComponent actionControl(String buttonKey, Consumer<SettingsScreen> action) {
        EssentialButton button = new EssentialButton(EssentialButton.Style.NEUTRAL,
                Component.translatable(buttonKey), pressed -> action.accept(this));
        button.sizing(Sizing.fixed(96), Sizing.fixed(16));

        return button;
    }

    private UIComponent linkControl(String url) {
        EssentialButton open = new EssentialButton(EssentialButton.Style.NEUTRAL,
                Component.translatable("gui.spwallet.settings.open"),
                pressed -> ConfirmLinkScreen.confirmLinkNow(this, url));
        open.sizing(Sizing.fixed(72), Sizing.fixed(16));

        return open;
    }

    private static SpacerComponent spacer() {
        SpacerComponent spacer = UIComponents.spacer();
        spacer.verticalSizing(Sizing.fixed(0));

        return spacer;
    }

    private static Surface panelSurface() {
        return EssentialColors.panelSurface(6);
    }

    private static Surface cardSurface() {
        return (context, component) -> Shapes.rounded(context, component.x(), component.y(), component.width(),
                component.height(), 5, EssentialColors.border());
    }

    private void changed() {
        SPWalletConfig.HANDLER.save();
    }

    /** Rebuilds the screen after a change that affects the colours or the scale of everything on it. */
    private void rebuild() {
        Minecraft.getInstance().setScreen(new SettingsScreen(this.parent, this.section, this.previousGuiScale));
    }
}
