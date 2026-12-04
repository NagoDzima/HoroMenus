package io.github.horonet.mixin;

import io.github.horonet.client.ScreenHandler;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hooks right around the call to renderBg() (the window background):
 * <ul>
 *   <li>before: draw the other windows and the inactive tabs, so they sit behind the open window;</li>
 *   <li>while renderBg runs: pretend the screen is sized so that "centred" == where the window really is.
 *       Vanilla CraftingScreen / InventoryScreen (and many modded screens) compute the background
 *       position from the screen size instead of topPos, which made moved windows split apart;</li>
 *   <li>after: draw the selected tab on top of the window edge, like the creative inventory.</li>
 * </ul>
 */
@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenMixin {
    @Shadow protected int leftPos;
    @Shadow protected int topPos;
    @Shadow protected int imageWidth;
    @Shadow protected int imageHeight;

    @Unique private int horonet$savedWidth;
    @Unique private int horonet$savedHeight;
    @Unique private boolean horonet$swapped;

    @Inject(method = "renderBackground",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;renderBg(Lnet/minecraft/client/gui/GuiGraphics;FII)V"),
            require = 0)
    private void horonet$beforeBg(GuiGraphics graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        AbstractContainerScreen<?> self = (AbstractContainerScreen<?>) (Object) this;
        ScreenHandler.beforeWindowBackground(self, graphics, mouseX, mouseY);

        Screen screen = self;
        int centredLeft = (screen.width - imageWidth) / 2;
        int centredTop = (screen.height - imageHeight) / 2;
        if (leftPos != centredLeft || topPos != centredTop) {
            horonet$savedWidth = screen.width;
            horonet$savedHeight = screen.height;
            screen.width = 2 * leftPos + imageWidth;
            screen.height = 2 * topPos + imageHeight;
            horonet$swapped = true;
        }
    }

    @Inject(method = "renderBackground",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;renderBg(Lnet/minecraft/client/gui/GuiGraphics;FII)V",
                    shift = At.Shift.AFTER),
            require = 0)
    private void horonet$afterBg(GuiGraphics graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        AbstractContainerScreen<?> self = (AbstractContainerScreen<?>) (Object) this;
        if (horonet$swapped) {
            Screen screen = self;
            screen.width = horonet$savedWidth;
            screen.height = horonet$savedHeight;
            horonet$swapped = false;
        }
        ScreenHandler.afterWindowBackground(self, graphics, mouseX, mouseY);
    }
}
