package io.github.holomenus.mixin;

import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Lets the Window Manager screen place slots where its layout puts them (Slot.x / y are final). */
@Mixin(Slot.class)
public interface SlotAccessor {
    @Mutable
    @Accessor("x")
    void holomenus$setX(int x);

    @Mutable
    @Accessor("y")
    void holomenus$setY(int y);
}
