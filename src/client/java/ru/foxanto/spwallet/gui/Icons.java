package ru.foxanto.spwallet.gui;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * The mod's pixel icons, 9×9 like the font, drawn in textures/icon and mapped to characters of the
 * Private Use Area in assets/minecraft/font/default.json — so they never stand in for a real
 * character in anyone's chat. They take the colour of the text they are in.
 */
public final class Icons {
    public static final String BELL = "\uE100";
    public static final String BELL_OFF = "\uE101";
    public static final String GEAR = "\uE102";
    public static final String REFRESH = "\uE103";
    public static final String SEND = "\uE104";
    public static final String STAR = "\uE105";
    public static final String STAR_OFF = "\uE106";
    public static final String COPY = "\uE107";
    public static final String PERSON = "\uE108";
    public static final String CLOCK = "\uE109";
    public static final String PHONE = "\uE10A";
    public static final String LEFT = "\uE10B";
    public static final String RIGHT = "\uE10C";
    public static final String PLUS = "\uE10D";
    public static final String TRASH = "\uE10E";
    /** A monitor, for the display section of the settings. */
    public static final String DISPLAY = "\uE10F";
    /** An "i" in a circle, for the about section of the settings. */
    public static final String INFO = "\uE110";
    /** A bank card, for the payment settings. */
    public static final String CARD = "\uE111";
    /** A speaker, for the sound settings. */
    public static final String SOUND = "\uE112";
    /** A wallet, for the wallet behaviour. */
    public static final String WALLET = "\uE113";
    /** A speech bubble, for the chat notifications. */
    public static final String CHAT = "\uE114";
    /** A crescent, for the do-not-disturb mode. */
    public static final String MOON = "\uE115";
    /** A chest, for the inventory panels. */
    public static final String CHEST = "\uE116";
    /** A diamond, for the ore count. */
    public static final String ORE = "\uE117";
    /** A half-filled circle, for the theme. */
    public static final String PALETTE = "\uE118";
    /** A magnifier, for the settings search. */
    public static final String SEARCH = "\uE119";
    /** A downward chevron, for what opens a list. */
    public static final String CHEVRON_DOWN = "\uE11A";
    /** A QR code, for the code scanning. */
    public static final String QR = "\uE11B";
    /** A tick, for what asks before it happens. */
    public static final String CHECK = "\uE11C";
    /** A cross, for clearing what was typed. */
    public static final String CLOSE = "\uE11D";

    private Icons() {}

    /** An icon, a space, then {@code text}. */
    public static MutableComponent with(String icon, Component text) {
        return Component.literal(icon + " ").append(text);
    }
}
