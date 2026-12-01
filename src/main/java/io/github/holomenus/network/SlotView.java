package io.github.holomenus.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

/**
 * One slot of a menu: its index in the menu, its position inside the GUI and what lies in it.
 * {@code transferable}: items live in the block itself, so they can be moved while the window is only pinned.
 */
public record SlotView(int index, int x, int y, boolean playerInv, boolean transferable, ItemStack stack) {
    public static final StreamCodec<RegistryFriendlyByteBuf, SlotView> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SlotView::index,
            ByteBufCodecs.VAR_INT, SlotView::x,
            ByteBufCodecs.VAR_INT, SlotView::y,
            ByteBufCodecs.BOOL, SlotView::playerInv,
            ByteBufCodecs.BOOL, SlotView::transferable,
            ItemStack.OPTIONAL_STREAM_CODEC, SlotView::stack,
            SlotView::new);

    public boolean sameAs(SlotView o) {
        return index == o.index && x == o.x && y == o.y && playerInv == o.playerInv && transferable == o.transferable
                && ItemStack.matches(stack, o.stack);
    }
}
