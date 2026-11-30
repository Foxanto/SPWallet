package ru.foxanto.spworldspay.mixin.client;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Where the inventory window is, so the card panel can sit beside it. */
@Mixin(AbstractContainerScreen.class)
public interface AbstractContainerScreenAccessor {
    @Accessor("leftPos")
    int spworldspay$leftPos();

    @Accessor("topPos")
    int spworldspay$topPos();

    @Accessor("imageWidth")
    int spworldspay$imageWidth();

    @Accessor("imageHeight")
    int spworldspay$imageHeight();
}
