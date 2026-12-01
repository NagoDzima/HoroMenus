package io.github.holomenus.manager;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

/**
 * A slot of a linked block inside the Window Manager menu. The screen places it (x / y are moved by the
 * client layout) and hides the ones of tabs that are not shown ({@link #shown}).
 */
public class ManagerSlot extends SlotItemHandler {
    /** Index of the link this slot belongs to. */
    public final int link;
    /** Can items be placed directly (the storage supports setting a slot)? Otherwise only taking works. */
    private final boolean placeable;
    /** Client only: drawn and clickable right now. */
    public boolean shown = true;

    public ManagerSlot(IItemHandler handler, int index, int link, boolean placeable) {
        super(handler, index, 0, 0);
        this.link = link;
        this.placeable = placeable;
    }

    /**
     * Vanilla's own placing (and drag-splitting) writes into the slot directly, which skips the storage's rules
     * and is unsafe for storages that cannot be written that way. ManagerMenu.clicked() does every click on these
     * slots itself through insert / extract, so vanilla is never allowed to place here.
     */
    @Override
    public boolean mayPlace(ItemStack stack) {
        return false;
    }

    /** Whether this storage takes items through clicks at all (only a hint for the screen). */
    public boolean placeable() {
        return placeable;
    }

    @Override
    public boolean isActive() {
        return shown;
    }
}
