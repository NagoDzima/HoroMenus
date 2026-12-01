package io.github.holomenus.mixin;

import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Used to put the cursor back where it was after switching between pinned windows. */
@Mixin(MouseHandler.class)
public interface MouseHandlerAccessor {
    @Accessor("xpos")
    void holomenus$setXpos(double value);

    @Accessor("ypos")
    void holomenus$setYpos(double value);
}
