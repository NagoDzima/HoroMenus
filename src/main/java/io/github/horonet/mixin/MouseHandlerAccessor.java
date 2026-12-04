package io.github.horonet.mixin;

import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Used to put the cursor back where it was after switching between pinned windows. */
@Mixin(MouseHandler.class)
public interface MouseHandlerAccessor {
    @Accessor("xpos")
    void horonet$setXpos(double value);

    @Accessor("ypos")
    void horonet$setYpos(double value);
}
