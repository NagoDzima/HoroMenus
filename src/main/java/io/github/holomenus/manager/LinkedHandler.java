package io.github.holomenus.manager;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/**
 * The item storage of one linked block, looked up live through NeoForge's capability cache (so it follows the
 * block being replaced or broken). A fixed number of slots, the size the menu was built with: slots past the
 * real size, or of a block that is gone or unloaded, are simply empty and accept nothing.
 */
final class LinkedHandler implements IItemHandlerModifiable {
    private final ServerLevel level;
    private final BlockPos pos;
    private final BlockCapabilityCache<IItemHandler, Direction> cache;
    private final int size;

    LinkedHandler(ServerLevel level, BlockPos pos, int size) {
        this.level = level;
        this.pos = pos;
        this.cache = BlockCapabilityCache.create(Capabilities.ItemHandler.BLOCK, level, pos, null);
        this.size = size;
    }

    /** How many slots the block has right now (0 if it has no item storage). */
    static int slotsOf(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos)) {
            return 0;
        }
        IItemHandler h = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null);
        return h == null ? 0 : h.getSlots();
    }

    /** Can items be placed straight into a slot (needed for normal clicks)? */
    static boolean modifiable(ServerLevel level, BlockPos pos) {
        return level.isLoaded(pos)
                && level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null) instanceof IItemHandlerModifiable;
    }

    @Nullable
    private IItemHandler handler(int slot) {
        if (slot < 0 || slot >= size || !level.isLoaded(pos)) {
            return null;
        }
        IItemHandler h = cache.getCapability();
        return h != null && slot < h.getSlots() ? h : null;
    }

    @Override
    public int getSlots() {
        return size;
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        IItemHandler h = handler(slot);
        return h == null ? ItemStack.EMPTY : h.getStackInSlot(slot);
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        IItemHandler h = handler(slot);
        return h == null ? stack : h.insertItem(slot, stack, simulate);
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        IItemHandler h = handler(slot);
        return h == null ? ItemStack.EMPTY : h.extractItem(slot, amount, simulate);
    }

    @Override
    public int getSlotLimit(int slot) {
        IItemHandler h = handler(slot);
        return h == null ? 0 : h.getSlotLimit(slot);
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        IItemHandler h = handler(slot);
        return h != null && h.isItemValid(slot, stack);
    }

    /**
     * Never used for real changes: every click goes through insert / extract (ManagerMenu.clicked). Vanilla only
     * calls this to put items back after a check; an unsupported write is refused (and logged).
     */
    @Override
    public void setStackInSlot(int slot, ItemStack stack) {
        if (handler(slot) instanceof IItemHandlerModifiable m) {
            m.setStackInSlot(slot, stack);
        } else if (!stack.isEmpty()) {
            // never reached by our own click handling; log it loudly instead of crashing the game
            com.mojang.logging.LogUtils.getLogger().warn("Holo Menus: refused a direct write of {} into {}", stack, pos);
        }
    }

    boolean isModifiable() {
        return handler(0) instanceof IItemHandlerModifiable;
    }
}
