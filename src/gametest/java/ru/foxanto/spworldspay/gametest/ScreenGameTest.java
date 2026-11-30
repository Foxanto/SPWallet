package ru.foxanto.spworldspay.gametest;

import io.wispforest.owo.ui.component.TextBoxComponent;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;
import ru.foxanto.spworldspay.api.Card;
import ru.foxanto.spworldspay.api.Transaction;
import ru.foxanto.spworldspay.gui.AddCardScreen;
import ru.foxanto.spworldspay.gui.EssentialScreen;
import ru.foxanto.spworldspay.gui.MessageScreen;
import ru.foxanto.spworldspay.gui.WalletScreen;
import ru.foxanto.spworldspay.config.GradientScreen;
import ru.foxanto.spworldspay.config.SPWorldsPayConfig;
import ru.foxanto.spworldspay.config.SettingsScreen;
import ru.foxanto.spworldspay.config.Theme;
import ru.foxanto.spworldspay.gui.component.SettingDropdown;
import ru.foxanto.spworldspay.gui.component.SettingSlider;
import ru.foxanto.spworldspay.gui.component.SettingSwitch;
import ru.foxanto.spworldspay.util.SPServer;
import ru.foxanto.spworldspay.util.TransferMode;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * Opens every screen of the mod and checks that owo managed to build it.
 *
 * <p>owo catches exceptions thrown from {@code build} and only shows a toast, so a broken layout
 * looks like an empty screen rather than a crash. This test is what turns that into a failure.
 *
 * <p>No card is saved beforehand on purpose: a card in the list would make the balance labels call
 * the live SPWorlds API.
 */
public class ScreenGameTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        if (ru.foxanto.spworldspay.util.DebugData.showcase()) return;
        SignPaymentGameTest.run();
        HangingSignGameTest.run(context);

        openAndCheck(context, "wallet", () -> new WalletScreen(SPServer.SP));
        openAndCheck(context, "wallet_from_sign",
                () -> new WalletScreen(SPServer.SPM, new Transaction("12345", 64, "Test")));
        openAndCheck(context, "wallet_by_nickname", () -> new WalletScreen(SPServer.SP, "Foxanto"));
        openAndCheck(context, "add_card",
                () -> new AddCardScreen(SPServer.SP, new Card("Test card", "0000", "token")));
        openAndCheck(context, "message", () -> new MessageScreen(
                Component.translatable("gui.spworldspay.title.success"),
                Component.translatable("gui.spworldspay.description.balance")));

        checkSettings(context);

        checkAmbiguousTarget(context);

        // Every screen again in the light theme, for the same "owo could build it" check and for a
        // screenshot of each to look over.
        context.runOnClient(client -> SPWorldsPayConfig.get().theme = Theme.LIGHT);
        openAndCheck(context, "light_wallet", () -> new WalletScreen(SPServer.SP));
        openAndCheck(context, "light_add_card",
                () -> new AddCardScreen(SPServer.SP, new Card("Test card", "0000", "token")));
        openAndCheck(context, "light_message", () -> new MessageScreen(
                Component.translatable("gui.spworldspay.title.success"),
                Component.translatable("gui.spworldspay.description.balance")));
        context.runOnClient(client -> SPWorldsPayConfig.get().theme = Theme.DARK);

        checkKeyBindings(context);

        context.setScreen(() -> null);
        context.restoreDefaultGameOptions();
    }

    /**
     * Both key bindings have to reach the vanilla controls screen, which is what makes them
     * rebindable. Checked against the options rather than a screenshot, because the list has to be
     * scrolled to reach the mod's own category.
     */
    private static void checkKeyBindings(ClientGameTestContext context) {
        String problem = context.computeOnClient(client -> {
            for (String name : List.of("key.spworldspay.open_wallet_screen", "key.spworldspay.interact")) {
                KeyMapping mapping = Arrays.stream(client.options.keyMappings)
                        .filter(candidate -> candidate.getName().equals(name))
                        .findFirst()
                        .orElse(null);

                if (mapping == null) {
                    return name + " is missing from the controls screen";
                }

                String category = mapping.getCategory().id().toString();

                if (!category.equals("spworldspay:wallet")) {
                    return name + " sits in category " + category + " instead of spworldspay:wallet";
                }
            }

            return null;
        });

        if (problem != null) {
            throw new AssertionError("Key bindings are wrong: " + problem);
        }

        context.setScreen(() -> new KeyBindsScreen(null, Minecraft.getInstance().options));
        context.waitTicks(5);
        context.takeScreenshot("key_binds");
    }

    /**
     * Every section of the settings screen builds, and its switch and slider really change the
     * config. The sections are opened one after another, each with a screenshot to look over.
     */
    private static void checkSettings(ClientGameTestContext context) {
        for (SettingsScreen.Section section : SettingsScreen.Section.values()) {
            openAndCheck(context, "settings_" + section.name().toLowerCase(Locale.ROOT),
                    () -> new SettingsScreen(null, section));
        }

        context.setScreen(() -> new SettingsScreen(null, SettingsScreen.Section.DISPLAY));
        context.waitTicks(5);

        boolean before = context.computeOnClient(client -> SPWorldsPayConfig.get().snowfall);
        Ui.click(context, component -> component instanceof SettingSwitch, "a switch");
        boolean after = context.computeOnClient(client -> SPWorldsPayConfig.get().snowfall);

        if (before == after) {
            throw new AssertionError("Clicking a switch did not change the setting it stands for");
        }

        context.runOnClient(client -> {
            SPWorldsPayConfig.get().snowfall = before;
            SPWorldsPayConfig.HANDLER.save();
        });

        checkDropdown(context);
        checkSearch(context);
        checkGradient(context);

        // The lower half of a long section: a slider really moves, and the screenshot shows its rows.
        context.setScreen(() -> new SettingsScreen(null, SettingsScreen.Section.BEHAVIOUR));
        context.waitTicks(5);

        double volumeBefore = context.computeOnClient(client -> SPWorldsPayConfig.get().paymentSoundVolume);
        Ui.click(context, component -> component instanceof SettingSlider, "a slider");
        context.takeScreenshot("settings_slider");
        context.getInput().pressKey(GLFW.GLFW_KEY_RIGHT);
        context.waitTicks(5);

        double volumeAfter = context.computeOnClient(client -> SPWorldsPayConfig.get().paymentSoundVolume);

        if (Math.abs(volumeBefore - volumeAfter) < 0.001) {
            throw new AssertionError("Moving a slider did not change the setting it stands for");
        }

        context.runOnClient(client -> {
            SPWorldsPayConfig.get().paymentSoundVolume = (float) volumeBefore;
            SPWorldsPayConfig.HANDLER.save();
        });

        context.runOnClient(client -> SPWorldsPayConfig.get().theme = Theme.LIGHT);
        openAndCheck(context, "light_settings", () -> new SettingsScreen(null, SettingsScreen.Section.DISPLAY));
        context.runOnClient(client -> SPWorldsPayConfig.get().theme = Theme.DARK);
    }

    /** The value picker of an enum option really drops down and changes what it shows. */
    private static void checkDropdown(ClientGameTestContext context) {
        context.setScreen(() -> new SettingsScreen(null, SettingsScreen.Section.DISPLAY));
        context.waitTicks(5);

        Theme before = context.computeOnClient(client -> SPWorldsPayConfig.get().theme);
        Ui.click(context, component -> component instanceof SettingDropdown<?>, "a dropdown");
        context.waitTicks(5);
        context.takeScreenshot("settings_dropdown");
        Ui.click(context, Ui.text(before == Theme.DARK ? "Light" : "Dark"), "a dropdown option");
        context.waitTicks(10);

        Theme after = context.computeOnClient(client -> SPWorldsPayConfig.get().theme);

        if (after == before) {
            throw new AssertionError("Picking a value in a dropdown did not change the setting");
        }

        context.runOnClient(client -> {
            SPWorldsPayConfig.get().theme = Theme.DARK;
            SPWorldsPayConfig.HANDLER.save();
        });
    }

    /**
     * The search box finds an option of another section, says so when nothing matches, and Escape
     * clears it instead of closing the screen.
     */
    private static void checkSearch(ClientGameTestContext context) {
        context.setScreen(() -> new SettingsScreen(null, SettingsScreen.Section.BEHAVIOUR));
        context.waitTicks(5);

        if (Ui.exists(context, Ui.text("Theme"))) {
            throw new AssertionError("The behaviour section should not show the theme option");
        }

        Ui.click(context, component -> component instanceof TextBoxComponent, "the search box");
        // Upper case on purpose: the search has to fold case, whatever was typed.
        context.getInput().typeChars("THEME");
        context.waitTicks(5);

        if (!Ui.exists(context, Ui.text("Theme"))) {
            throw new AssertionError("Searching for 'theme' should find the theme option");
        }

        context.takeScreenshot("settings_search");

        context.getInput().typeChars("zz");
        context.waitTicks(5);

        if (!Ui.exists(context, Ui.text("Nothing found. Try another word."))) {
            throw new AssertionError("A search without matches should say so");
        }

        context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
        context.waitTicks(5);

        if (Ui.exists(context, Ui.text("Theme"))) {
            throw new AssertionError("Escape should clear the search");
        }
    }

    /** The gradient theme paints the wallet, the settings and its editor, with every row readable. */
    private static void checkGradient(ClientGameTestContext context) {
        context.runOnClient(client -> SPWorldsPayConfig.get().theme = Theme.GRADIENT);

        openAndCheck(context, "settings_gradient",
                () -> new SettingsScreen(null, SettingsScreen.Section.DISPLAY));
        openAndCheck(context, "gradient_editor", () -> new GradientScreen(null));
        Ui.click(context, component -> component.getClass().getSimpleName().equals("ColorSwatch"),
                "a colour swatch");
        context.waitTicks(5);
        context.takeScreenshot("gradient_picker");
        openAndCheck(context, "wallet_gradient", () -> new WalletScreen(SPServer.SP));

        context.runOnClient(client -> {
            SPWorldsPayConfig.get().theme = Theme.DARK;
            SPWorldsPayConfig.HANDLER.save();
        });
    }

    /**
     * A target that is both a card number and a possible name has to end up on the by-nickname
     * form, because a player of that name exists. {@code DebugData} answers every lookup with a
     * card list, so in a dev environment the player always exists.
     */
    private static void checkAmbiguousTarget(ClientGameTestContext context) {
        context.setScreen(() -> new WalletScreen(SPServer.SP, "FURRY", 0, ""));

        // The lookup hands its answer back to the client thread, so it lands a tick or two later.
        context.waitTicks(10);

        String problem = context.computeOnClient(client -> {
            if (!(client.screen instanceof WalletScreen wallet)) {
                return "the wallet is not open any more";
            }

            return wallet.mode() == TransferMode.NICKNAME
                    ? null
                    : "it stayed on the " + wallet.mode() + " form";
        });

        if (problem != null) {
            throw new AssertionError("FURRY should have been read as a nickname: " + problem);
        }

        context.takeScreenshot("wallet_ambiguous_target");
    }

    private static void openAndCheck(ClientGameTestContext context, String name,
                                     Supplier<? extends Screen> screen) {
        context.setScreen(screen::get);
        context.waitTicks(5);

        // A screen owo failed to build closes itself on the first render, so "is it still open" has
        // to be asked before "did it fail" - otherwise a broken screen looks like a passing test.
        String problem = context.computeOnClient(client -> {
            if (!(client.screen instanceof EssentialScreen essential)) {
                return "it closed itself, which is what owo does after build() threw";
            }

            return essential.failedToBuild() ? "owo could not build it" : null;
        });

        if (problem != null) {
            throw new AssertionError("The " + name + " screen is broken: " + problem);
        }

        String rawKey = context.computeOnClient(Ui::rawKey);

        if (rawKey != null) {
            throw new AssertionError("The " + name + " screen shows the untranslated key " + rawKey);
        }

        context.takeScreenshot(name);
    }
}
