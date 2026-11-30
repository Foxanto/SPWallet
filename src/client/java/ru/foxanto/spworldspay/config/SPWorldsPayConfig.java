package ru.foxanto.spworldspay.config;

import com.google.gson.GsonBuilder;
import dev.isxander.yacl3.config.v2.api.ConfigClassHandler;
import dev.isxander.yacl3.config.v2.api.SerialEntry;
import dev.isxander.yacl3.config.v2.api.serializer.GsonConfigSerializerBuilder;
import net.fabricmc.loader.api.FabricLoader;
import ru.foxanto.spworldspay.SPWorldsPay;
import ru.foxanto.spworldspay.util.LegacyFiles;
import ru.foxanto.spworldspay.util.PaymentSound;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class SPWorldsPayConfig {
    public static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("spworldspay.json5");

    static {
        LegacyFiles.copyFileIfMissing(FILE, "spwallet.json5");
    }

    public static final ConfigClassHandler<SPWorldsPayConfig> HANDLER = ConfigClassHandler.createBuilder(SPWorldsPayConfig.class)
            .id(SPWorldsPay.id("config"))
            .serializer(config -> GsonConfigSerializerBuilder.create(config)
                    .setPath(FILE)
                    .setJson5(true)
                    .appendGsonBuilder(GsonBuilder::setPrettyPrinting)
                    .build())
            .build();
    /** Debuging mode */
    @SerialEntry
    public boolean isDebuging = false;

    /** Offer to save a card when the server prints its "Управление картой" message. */
    @SerialEntry
    public boolean captureCardMessages = true;

    /** Open the transfer screen when a player is right clicked with the modifier held. */
    @SerialEntry
    public boolean playerTransfers = true;

    /** Open the transfer screen when a sign whose first line is {@code #SPWP} is used. */
    @SerialEntry
    public boolean signPayments = true;

    /**
     * Read QR codes drawn on maps: by clicking a framed map with the modifier held, or with the scan
     * key, which also looks at a held map and, failing that, the whole screen.
     */
    @SerialEntry
    public boolean qrPayments = true;

    /**
     * Ask before sending a transfer of more than this many АР; {@code 0} never asks. Five stacks by
     * default: more than a typo usually costs, less than most real purchases.
     */
    @SerialEntry
    public int confirmTransferAbove = 5 * AmountFormat.STACK;

    /** Play a chime when a transfer goes through. */
    @SerialEntry
    public boolean paymentSound = true;

    /**
     * Which sound that is, as {@link ru.foxanto.spworldspay.util.PaymentSound} saves it: a sound event,
     * an {@code .ogg} from a resource pack or a file from the audios folder.
     */
    @SerialEntry
    public String paymentSoundChoice = PaymentSound.DEFAULT;

    /** How loud the mod's sounds are, from 0 to 1. */
    @SerialEntry
    public float paymentSoundVolume = 0.8F;

    /**
     * Show a notification when a card's balance goes up. A stopgap until the SPWorlds API can list
     * transactions: the mod checks the balances every {@link #incomingCheckSeconds} and reports any rise.
     */
    @SerialEntry
    public boolean incomingNotifications = true;

    /**
     * How often the balances are checked for that, in seconds. Each check is one request per card;
     * with many cards the checks are spaced out further so the API's 200 requests a minute are not
     * used up.
     */
    @SerialEntry
    public int incomingCheckSeconds = 5;

    /**
     * Do not disturb: no popups, sounds or chat lines for incoming money. What comes in meanwhile is
     * summed up per card and shown once this is turned off. Kept across restarts, like a phone's.
     */
    @SerialEntry
    public boolean doNotDisturb = false;

    /** Money coming in below this many АР is not announced; it still goes into the journal. */
    @SerialEntry
    public int incomingMinAmount = 0;

    /** Also put each incoming money notification into the chat, where it stays. */
    @SerialEntry
    public boolean incomingToChat = false;

    /** Play a sound with that notification. */
    @SerialEntry
    public boolean incomingSound = true;

    /** Which sound, saved the same way as {@link #paymentSoundChoice}. */
    @SerialEntry
    public String incomingSoundChoice = PaymentSound.DEFAULT_INCOMING;

    /**
     * Where the notifications appear, as a fraction of the free room like {@link #hudX}: the bottom
     * left corner by default.
     */
    @SerialEntry
    public float notificationX = 0;

    /** Below zero: right under the favourite cards on the HUD, until the player moves it. */
    @SerialEntry
    public float notificationY = -1;

    /** Скачивать новые версии SPWorldsPay с GitHub и ставить их при выходе из игры. */
    @SerialEntry
    public boolean autoUpdate = true;

    /** Публичный список спонсоров дашборда SPWorlds Pay. */
    @SerialEntry
    public String sponsorApiUrl = "https://spworldspay.dash.sniffsniff.ru/api/sponsors";

    /** Which palette the mod's screens and panels are drawn in. */
    @SerialEntry
    public Theme theme = Theme.DARK;

    /** Light pixel snow on the background of the mod's screens; a New Year decoration. */
    @SerialEntry
    public boolean snowfall = true;

    /**
     * The stops of the gradient theme, top to bottom: a colour and where along the screen it sits,
     * from 0 to 1. At least two are needed; the editor keeps it that way.
     */
    @SerialEntry
    public List<GradientStop> gradientStops = new ArrayList<>(List.of(
            new GradientStop("#1B2A4A", 0F),
            new GradientStop("#6A2C70", 0.55F),
            new GradientStop("#B83B5E", 1F)));

    /** The colour of the text in the gradient theme, as {@code #RRGGBB}. */
    @SerialEntry
    public String gradientTextColor = "#FFFFFF";

    /** How card balances and transfer amounts are written: in stacks of 64 (the default) or as one number. */
    @SerialEntry
    public AmountFormat cardAmountFormat = AmountFormat.STACKS;

    /** How the counted ore is written, apart from the cards: in stacks of 64 (the default) or as one number. */
    @SerialEntry
    public AmountFormat oreAmountFormat = AmountFormat.STACKS;

    /** Show the balances of the saved cards on the HUD. */
    @SerialEntry
    public boolean hudEnabled = true;

    /**
     * Where the HUD balances sit, as a fraction of the free room across and down the screen:
     * {@code 0} is the left or top edge, {@code 1} the right or bottom one.
     */
    @SerialEntry
    public float hudX = 0;

    @SerialEntry
    public float hudY = 0;

    /** Show the saved cards next to the player's inventory. */
    @SerialEntry
    public boolean inventoryPanel = true;

    /** Which side of the inventory that panel is on. */
    @SerialEntry
    public PanelSide inventoryPanelSide = PanelSide.RIGHT;

    /**
     * Where the inventory panel sits when it was dragged ({@link PanelSide#FREE}), as a fraction of
     * the free room across and down the screen, like {@link #hudX} and {@link #hudY}.
     */
    @SerialEntry
    public float inventoryPanelX = 1;

    @SerialEntry
    public float inventoryPanelY = 0;

    /** Show a panel counting the diamond ore (АР) in the inventory and its shulker boxes. */
    @SerialEntry
    public boolean oreCounter = true;

    /** Add the АР a shulker box holds to its tooltip. */
    @SerialEntry
    public boolean oreTooltip = true;

    /** Hide that panel while there is no ore to count. */
    @SerialEntry
    public boolean orePanelHideEmpty = false;

    /**
     * Which side of the inventory the ore panel is on. It shares the right with the card panel by
     * default and stacks under it, since the left is where the recipe book opens.
     */
    @SerialEntry
    public PanelSide orePanelSide = PanelSide.RIGHT;

    /** Where the ore panel sits when it was dragged, like {@link #inventoryPanelX}. */
    @SerialEntry
    public float orePanelX = 1;

    @SerialEntry
    public float orePanelY = 1;

    /**
     * Force GUI scale 2 while the wallet is open, like SPWorlds Pay did. The screen is laid out for
     * that scale, so turning this off can make it look cramped on other scales.
     */
    @SerialEntry
    public boolean forceGuiScale = true;

    /** Hide the wallet's side column with the templates and the journal; the arrow in its header toggles it. */
    @SerialEntry
    public boolean sidePanelCollapsed = false;

    public static SPWorldsPayConfig get() {
        return HANDLER.instance();
    }

    public static void load() {
        HANDLER.load();
    }

    /** One colour of the gradient theme and where it sits. */
    public static class GradientStop {
        /** {@code #RRGGBB}. */
        public String color = "#FFFFFF";
        /** Where along the screen the colour sits, 0 at the top and 1 at the bottom. */
        public float position = 0;

        public GradientStop() {}

        public GradientStop(String color, float position) {
            this.color = color;
            this.position = position;
        }
    }
}
