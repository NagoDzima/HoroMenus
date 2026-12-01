package io.github.holomenus.mixin;

import javax.annotation.Nullable;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Lets us move a container screen (its window position is protected). */
@Mixin(AbstractContainerScreen.class)
public interface AbstractContainerScreenAccessor {
    @Accessor("leftPos")
    int holomenus$getLeftPos();

    @Accessor("leftPos")
    void holomenus$setLeftPos(int value);

    @Accessor("topPos")
    int holomenus$getTopPos();

    @Accessor("topPos")
    void holomenus$setTopPos(int value);

    @Accessor("imageWidth")
    int holomenus$getImageWidth();

    @Accessor("imageHeight")
    int holomenus$getImageHeight();

    @Accessor("hoveredSlot")
    @Nullable
    Slot holomenus$getHoveredSlot();

    @Accessor("isQuickCrafting")
    boolean holomenus$isQuickCrafting();
}
