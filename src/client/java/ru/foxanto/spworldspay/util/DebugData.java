package ru.foxanto.spworldspay.util;

import net.fabricmc.loader.api.FabricLoader;
import ru.foxanto.spworldspay.api.Card;
import ru.foxanto.spworldspay.api.CardColor;
import ru.foxanto.spworldspay.api.PlayerCard;
import ru.foxanto.spworldspay.config.SPWorldsPayConfig;

import java.util.List;
import java.util.Map;

/**
 * Stand-in data for working on the mod without an SPWorlds account.
 *
 * <p>While this is active the wallet opens on any server and the API is never called: card lists,
 * balances and card numbers all come from here. Both the storage and {@code SPWorldsApi} read the
 * same constants, so a debug card always has the same number.
 */
public final class DebugData {
    private static final Card SP_MAIN = new Card("Основная", "debug-sp-main", "debug-token");
    private static final Card SP_SAVINGS = new Card("Копилка", "debug-sp-savings", "debug-token");
    private static final Card SPM_SHOP = new Card("Магазин", "debug-spm-shop", "debug-token");

    private static final Map<SPServer, List<Card>> CARDS = Map.of(
            SPServer.SP, List.of(SP_MAIN, SP_SAVINGS),
            SPServer.SPM, List.of(SPM_SHOP));

    // For presentation shots (-Dspworldspay.showcase): four cards of different colours and balances.
    private static final Card SHOW_MAIN = new Card("Основная", "show-main", "debug-token");
    private static final Card SHOW_SAVINGS = new Card("Сбережения", "show-savings", "debug-token");
    private static final Card SHOW_DONATIONS = new Card("Донаты", "show-donations", "debug-token");
    private static final Card SHOW_SHOP = new Card("Магазин", "show-shop", "debug-token");
    private static final List<Card> SHOW_CARDS = List.of(SHOW_MAIN, SHOW_SAVINGS, SHOW_DONATIONS, SHOW_SHOP);
    private static final Map<String, String> SHOW_NUMBERS = Map.of(
            SHOW_MAIN.id(), "00042", SHOW_SAVINGS.id(), "87664", SHOW_DONATIONS.id(), "12323", SHOW_SHOP.id(), "00001");
    private static final Map<String, CardColor> SHOW_COLORS = Map.of(
            SHOW_MAIN.id(), CardColor.GREEN, SHOW_SAVINGS.id(), CardColor.PURPLE,
            SHOW_DONATIONS.id(), CardColor.YELLOW, SHOW_SHOP.id(), CardColor.ORANGE);
    private static final Map<String, Integer> SHOW_BALANCES = Map.of(
            SHOW_MAIN.id(), 1754, SHOW_SAVINGS.id(), 8730, SHOW_DONATIONS.id(), 123, SHOW_SHOP.id(), 4242);

    /** Presentation shots: other cards, nothing for tests to rely on. */
    public static boolean showcase() {
        return Boolean.getBoolean("spworldspay.showcase");
    }

    private static final Map<String, String> NUMBERS = Map.of(
            SP_MAIN.id(), "10001",
            SP_SAVINGS.id(), "10002",
            SPM_SHOP.id(), "SH0P1");

    private static final Map<String, CardColor> COLORS = Map.of(
            SP_MAIN.id(), CardColor.BLUE,
            SP_SAVINGS.id(), CardColor.YELLOW,
            SPM_SHOP.id(), CardColor.GREEN);

    /** The balance every debug card reports. */
    public static final int BALANCE = 1337;

    /** What any nickname resolves to while debugging. */
    private static final List<PlayerCard> PLAYER_CARDS = List.of(
            new PlayerCard("Кошелёк", "31337"),
            new PlayerCard("Донаты", "FURRY"));

    private DebugData() {}

    public static boolean enabled() {
        return SPWorldsPayConfig.get().isDebuging || FabricLoader.getInstance().isDevelopmentEnvironment();
    }

    /** The cards to pretend the player has on {@code server}. */
    public static List<Card> cards(SPServer server) {
        if (showcase()) return server == SPServer.SP ? SHOW_CARDS : List.of();
        return CARDS.getOrDefault(server, List.of());
    }

    /** Card id to card number, for every debug card. */
    public static Map<String, String> numbers() {
        return showcase() ? SHOW_NUMBERS : NUMBERS;
    }

    /** The colour of the debug card {@code id}, sent as an index the way the real API does. */
    public static CardColor color(String id) {
        return (showcase() ? SHOW_COLORS : COLORS).getOrDefault(id, CardColor.BLUE);
    }

    /** The balance of the debug card {@code id}. */
    public static int balance(String id) {
        return showcase() ? SHOW_BALANCES.getOrDefault(id, BALANCE) : BALANCE;
    }

    /** The cards any looked-up nickname is pretended to own. */
    public static List<PlayerCard> playerCards() {
        return PLAYER_CARDS;
    }
}
