package io.github.holomenus.mixin;

import io.github.holomenus.client.ScreenHandler;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.AbstractFurnaceScreen;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.LoomScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Vanilla throws the carried item when you click / release "outside the window". Our pinned windows, tabs
 * and the small gaps between them are not outside: there vanilla uses slot -1 (does nothing) instead of
 * -999 (throw), and its own click / quick-craft state machine still finishes normally.
 * The subclasses override the method without calling super, so they are hooked too.
 */
@Mixin({AbstractContainerScreen.class, AbstractFurnaceScreen.class, CraftingScreen.class,
        InventoryScreen.class, LoomScreen.class})
public abstract class ClickedOutsideMixin {
    @Inject(method = "hasClickedOutside", at = @At("HEAD"), cancellable = true, require = 0)
    private void holomenus$notOutside(double mouseX, double mouseY, int guiLeft, int guiTop, int button,
                                      CallbackInfoReturnable<Boolean> cir) {
        if (ScreenHandler.coversPoint((AbstractContainerScreen<?>) (Object) this, mouseX, mouseY)) {
            cir.setReturnValue(false);
        }
    }
}
