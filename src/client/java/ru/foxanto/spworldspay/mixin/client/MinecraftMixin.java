package ru.foxanto.spworldspay.mixin.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.foxanto.spworldspay.config.SPWorldsPayConfig;
import ru.foxanto.spworldspay.gui.WalletScreen;

/**
 * Restores the player's GUI scale when the wallet is replaced by another screen instead of being
 * closed, which bypasses {@link WalletScreen#onClose()}.
 *
 * <p>The settings screen restores its own scale in its {@code onClose()} and leaves it alone while
 * one of its child screens (the sound picker, the HUD editor) is on top.
 */
@Mixin(Minecraft.class)
public class MinecraftMixin {
    @Shadow
    public @Nullable Screen screen;

    @Inject(method = "setScreen", at = @At("HEAD"))
    private void spworldspay$restoreGuiScale(Screen screen, CallbackInfo ci) {
        if (screen instanceof WalletScreen) {
            return;
        }

        if (this.screen instanceof WalletScreen wallet && !wallet.closing && SPWorldsPayConfig.get().forceGuiScale) {
            WalletScreen.applyGuiScale(wallet.previousGuiScale());
        }
    }
}
