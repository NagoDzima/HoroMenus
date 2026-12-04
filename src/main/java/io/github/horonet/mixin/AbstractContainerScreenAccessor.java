package io.github.horonet.mixin;

import javax.annotation.Nullable;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Lets us move a container screen (its window position is protected). */
@Mixin(AbstractContainerScreen.class)
public interface AbstractContainerScreenAccessor {
    @Accessor("leftPos")
    int horonet$getLeftPos();

    @Accessor("leftPos")
    void horonet$setLeftPos(int value);

    @Accessor("topPos")
    int horonet$getTopPos();

    @Accessor("topPos")
    void horonet$setTopPos(int value);

    @Accessor("imageWidth")
    int horonet$getImageWidth();

    @Accessor("imageHeight")
    int horonet$getImageHeight();

    @Accessor("hoveredSlot")
    @Nullable
    Slot horonet$getHoveredSlot();

    @Accessor("isQuickCrafting")
    boolean horonet$isQuickCrafting();
}
