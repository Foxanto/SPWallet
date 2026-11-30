package ru.foxanto.spworldspay.gametest;

import io.wispforest.owo.ui.base.BaseOwoScreen;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.container.ScrollContainer;
import io.wispforest.owo.ui.core.OwoUIAdapter;
import io.wispforest.owo.ui.core.UIComponent;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

import java.lang.reflect.Field;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Predicate;

/**
 * Finds owo components on the open screen and clicks them where they are, so the tests do not
 * depend on where the layout happens to put things.
 */
final class Ui {
    private Ui() {}

    /**
     * A label, a button or a transparent button showing exactly {@code text}, give or take the
     * mod's icon in front of it.
     */
    static Predicate<UIComponent> text(String text) {
        return component -> (component instanceof LabelComponent label && bare(label.text().getString()).equals(text))
                || (component instanceof ButtonComponent button && bare(button.getMessage().getString()).equals(text));
    }

    /** The text without a leading icon from the Private Use Area and the space after it. */
    static String bare(String text) {
        char first = text.isEmpty() ? 0 : text.charAt(0);
        boolean icon = first >= 0xE000 && first <= 0xF8FF;
        return text.length() > 2 && icon && text.charAt(1) == ' ' ? text.substring(2) : text;
    }

    static UIComponent find(Minecraft client, Predicate<UIComponent> wanted) {
        if (!(client.screen instanceof BaseOwoScreen<?> screen)) {
            return null;
        }

        try {
            Field field = BaseOwoScreen.class.getDeclaredField("uiAdapter");
            field.setAccessible(true);
            OwoUIAdapter<?> adapter = (OwoUIAdapter<?>) field.get(screen);
            AtomicReference<UIComponent> found = new AtomicReference<>();
            adapter.rootComponent.forEachDescendant(component -> {
                if (found.get() == null && wanted.test(component)) {
                    found.set(component);
                }
            });
            return found.get();
        } catch (ReflectiveOperationException error) {
            throw new AssertionError(error);
        }
    }

    static boolean exists(ClientGameTestContext context, Predicate<UIComponent> wanted) {
        return context.computeOnClient(client -> find(client, wanted) != null);
    }

    /**
     * The first label of the open screen whose text is still a translation key, which is what a
     * missing lang entry looks like; {@code null} when every label resolved.
     */
    static String rawKey(Minecraft client) {
        if (!(client.screen instanceof BaseOwoScreen<?> screen)) {
            return null;
        }

        try {
            Field field = BaseOwoScreen.class.getDeclaredField("uiAdapter");
            field.setAccessible(true);
            OwoUIAdapter<?> adapter = (OwoUIAdapter<?>) field.get(screen);
            AtomicReference<String> found = new AtomicReference<>();
            adapter.rootComponent.forEachDescendant(component -> {
                if (found.get() != null || !(component instanceof LabelComponent label)) {
                    return;
                }

                String text = label.text().getString();

                if (text.startsWith("config.spworldspay.") || text.startsWith("gui.spworldspay.")
                        || text.startsWith("modmenu.")) {
                    found.set(text);
                }
            });
            return found.get();
        } catch (ReflectiveOperationException error) {
            throw new AssertionError(error);
        }
    }

    /** Scrolls the first matching component into view and clicks its middle. */
    static void click(ClientGameTestContext context, Predicate<UIComponent> wanted, String what) {
        context.runOnClient(client -> {
            UIComponent target = find(client, wanted);
            for (UIComponent parent = target == null ? null : target.parent(); parent != null; parent = parent.parent()) {
                if (parent instanceof ScrollContainer<?> scroll) {
                    scroll.scrollTo(target);
                    break;
                }
            }
        });
        context.waitTicks(5);
        double[] at = context.computeOnClient(client -> {
            UIComponent component = find(client, wanted);
            if (component == null) return null;
            double scale = client.getWindow().getGuiScale();
            return new double[] {(component.x() + component.width() / 2.0) * scale,
                    (component.y() + component.height() / 2.0) * scale};
        });
        if (at == null) throw new AssertionError("there should be " + what + " on the screen");
        context.getInput().setCursorPos(at[0], at[1]);
        context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        context.waitTicks(5);
    }
}
