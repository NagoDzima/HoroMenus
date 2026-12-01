package io.github.holomenus.manager;

import io.github.holomenus.Config;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * One menu with the real slots of every linked block, then the player's 36 slots. That is what lets you use
 * several storages at once without switching: vanilla only ever has one menu open, and this is it.
 * Modded machines show the item slots they expose (their own GUI, energy bars and buttons stay in their GUI).
 */
public class ManagerMenu extends AbstractContainerMenu {
    /** At most this many slots of one linked block are shown (huge storages would not fit anyway). */
    public static final int MAX_SLOTS_PER_LINK = 54;
    public static final int BUTTON_BIND = 0;
    public static final int BUTTON_FOCUS = 100;
    public static final int BUTTON_FOCUS_NONE = 99;
    /** Extra distance before an open manager closes, so stepping back a little does not close it. */
    public static final double CLOSE_MARGIN = 2.0;

    /** What the screen needs to know about one link. side / rank are edited by the screen. */
    public static final class LinkInfo {
        public final BlockPos pos;
        public final ResourceLocation block;
        public final int start;
        public final int count;
        public final boolean placeable;
        public int side;
        public int rank;

        LinkInfo(BlockPos pos, ResourceLocation block, int start, int count, boolean placeable, int side, int rank) {
            this.pos = pos;
            this.block = block;
            this.start = start;
            this.count = count;
            this.placeable = placeable;
            this.side = side;
            this.rank = rank;
        }
    }

    public final BlockPos managerPos;
    public final List<LinkInfo> links;
    public final int playerStart;
    private final int revision;
    @Nullable private final WindowManagerBlockEntity be;
    private final List<IItemHandler> handlers = new ArrayList<>();
    /** The link shown in the main window (shift-click from your inventory goes there first). */
    private int focus;

    // ------------------------------------------------------------------ opening

    /** Opens the manager for a player (server). */
    public static void open(ServerPlayer player, WindowManagerBlockEntity be) {
        List<LinkInfo> infos = describe((ServerLevel) be.getLevel(), be);
        int revision = be.revision();
        player.openMenu(new SimpleMenuProvider(
                        (id, inv, p) -> new ManagerMenu(id, inv, be, infos, revision),
                        Component.translatable("block.holomenus.window_manager")),
                buf -> write(buf, be.getBlockPos(), revision, infos));
    }

    private static List<LinkInfo> describe(ServerLevel level, WindowManagerBlockEntity be) {
        List<LinkInfo> out = new ArrayList<>();
        int start = 0;
        int max = Math.min(64, Config.SERVER.managerMaxLinks.get());
        for (WindowManagerBlockEntity.Link l : be.links()) {
            if (out.size() >= max) {
                break; // the client reads at most 64; never let the two disagree
            }
            int count = Math.min(MAX_SLOTS_PER_LINK, LinkedHandler.slotsOf(level, l.pos));
            ResourceLocation block = BuiltInRegistries.BLOCK.getKey(level.getBlockState(l.pos).getBlock());
            out.add(new LinkInfo(l.pos, block, start, count, LinkedHandler.modifiable(level, l.pos), l.side, l.rank));
            start += count;
        }
        return out;
    }

    private static void write(RegistryFriendlyByteBuf buf, BlockPos manager, int revision, List<LinkInfo> infos) {
        buf.writeBlockPos(manager);
        buf.writeVarInt(revision);
        buf.writeVarInt(infos.size());
        for (LinkInfo l : infos) {
            buf.writeBlockPos(l.pos);
            buf.writeResourceLocation(l.block);
            buf.writeVarInt(l.count);
            buf.writeBoolean(l.placeable);
            buf.writeVarInt(l.side);
            buf.writeVarInt(l.rank);
        }
    }

    // ------------------------------------------------------------------ construction

    /** Server side: slots backed by the linked blocks. */
    private ManagerMenu(int id, Inventory inv, WindowManagerBlockEntity be, List<LinkInfo> infos, int revision) {
        super(HoloRegistry.MANAGER_MENU.get(), id);
        this.managerPos = be.getBlockPos();
        this.links = infos;
        this.revision = revision;
        this.be = be;
        ServerLevel level = (ServerLevel) be.getLevel();
        for (int li = 0; li < infos.size(); li++) {
            LinkInfo l = infos.get(li);
            IItemHandler h = new LinkedHandler(level, l.pos, l.count);
            handlers.add(h);
            for (int i = 0; i < l.count; i++) {
                addSlot(new ManagerSlot(h, i, li, l.placeable));
            }
        }
        this.playerStart = slots.size();
        addPlayerSlots(inv);
    }

    /** Client side: the same slots, backed by plain storage the server keeps in sync. */
    public ManagerMenu(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        super(HoloRegistry.MANAGER_MENU.get(), id);
        this.managerPos = buf.readBlockPos();
        this.revision = buf.readVarInt();
        int n = Math.min(64, buf.readVarInt());
        this.links = new ArrayList<>(n);
        this.be = null;
        int start = 0;
        for (int li = 0; li < n; li++) {
            BlockPos pos = buf.readBlockPos();
            ResourceLocation block = buf.readResourceLocation();
            int count = Math.min(MAX_SLOTS_PER_LINK, buf.readVarInt());
            boolean placeable = buf.readBoolean();
            int side = buf.readVarInt();
            int rank = buf.readVarInt();
            links.add(new LinkInfo(pos, block, start, count, placeable, side, rank));
            IItemHandler h = new ItemStackHandler(count);
            handlers.add(h);
            for (int i = 0; i < count; i++) {
                addSlot(new ManagerSlot(h, i, li, placeable));
            }
            start += count;
        }
        this.playerStart = slots.size();
        addPlayerSlots(inv);
    }

    private void addPlayerSlots(Inventory inv) {
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inv, col + row * 9 + 9, 0, 0));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inv, col, 0, 0));
        }
    }

    // ------------------------------------------------------------------ behaviour

    @Override
    public boolean stillValid(Player player) {
        if (be == null) {
            return true; // client
        }
        if (be.isRemoved() || be.getLevel() != player.level() || be.revision() != revision
                || be.getLevel().getBlockEntity(managerPos) != be) {
            return false;
        }
        double range = Config.SERVER.managerOpenRange.get() + CLOSE_MARGIN;
        return player.distanceToSqr(Vec3.atCenterOf(managerPos)) <= range * range;
    }

    /** Buttons: 0 = use as my inventory (toggle); 100 + n = show link n in the main window. */
    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BUTTON_BIND && player instanceof ServerPlayer sp) {
            Binding.toggle(sp, managerPos);
            return true;
        }
        if (id == BUTTON_FOCUS_NONE) {
            focus = -1;
            return true;
        }
        if (id >= BUTTON_FOCUS && id < BUTTON_FOCUS + links.size()) {
            focus = id - BUTTON_FOCUS;
            return true;
        }
        return false;
    }

    /** The layout the player arranged (server). */
    public void applyLayout(Player player, List<Integer> sides, List<Integer> ranks) {
        if (be == null || !stillValid(player) || sides.size() != links.size() || ranks.size() != links.size()
                || be.links().size() != links.size()) {
            return;
        }
        List<Integer> s = new ArrayList<>(sides.size());
        List<Integer> r = new ArrayList<>(ranks.size());
        for (int i = 0; i < links.size(); i++) {
            int side = sides.get(i);
            s.add(side == WindowManagerBlockEntity.LEFT || side == WindowManagerBlockEntity.RIGHT
                    ? side : WindowManagerBlockEntity.TABS);
            r.add(Math.max(0, Math.min(255, ranks.get(i))));
        }
        be.applyLayout(s, r);
        for (int i = 0; i < links.size(); i++) {
            links.get(i).side = s.get(i);
            links.get(i).rank = r.get(i);
        }
    }

    // ------------------------------------------------------------------ clicks on linked slots

    /**
     * Every click on a slot of a linked block goes through the storage's own insert / extract, never through
     * vanilla's direct slot writes (which skip a machine's rules and, for storages that cannot be written
     * directly, could duplicate or delete items). Your own inventory slots stay fully vanilla.
     */
    @Override
    public void clicked(int index, int button, ClickType type, Player player) {
        if (index >= 0 && index < playerStart && slots.get(index) instanceof ManagerSlot ms) {
            switch (type) {
                case PICKUP -> pickup(ms, button);
                case SWAP -> swap(ms, button, player);
                case THROW -> {
                    if (getCarried().isEmpty()) {
                        int n = button == 0 ? 1 : ms.getItem().getMaxStackSize();
                        ItemStack out = ms.getItemHandler().extractItem(ms.getSlotIndex(), n, false);
                        if (!out.isEmpty()) {
                            player.drop(out, true);
                        }
                    }
                }
                case QUICK_MOVE, CLONE -> super.clicked(index, button, type, player);
                default -> { } // drag-splitting into linked slots and pick-all are not used here
            }
            return;
        }
        super.clicked(index, button, type, player);
    }

    private void pickup(ManagerSlot ms, int button) {
        IItemHandler h = ms.getItemHandler();
        int i = ms.getSlotIndex();
        ItemStack carried = getCarried();
        ItemStack inSlot = h.getStackInSlot(i);
        if (carried.isEmpty()) {
            if (inSlot.isEmpty()) {
                return;
            }
            int n = Math.min(inSlot.getCount(), inSlot.getMaxStackSize());
            if (button == 1) {
                n = (n + 1) / 2;
            }
            setCarried(h.extractItem(i, n, false));
            return;
        }
        // put down (right click: one), as far as the storage accepts it
        ItemStack offer = button == 1 ? carried.copyWithCount(1) : carried.copy();
        ItemStack rest = h.insertItem(i, offer, true);
        if (rest.getCount() < offer.getCount()) {
            rest = h.insertItem(i, offer, false);
            int used = offer.getCount() - rest.getCount();
            ItemStack left = carried.copy();
            left.shrink(used);
            setCarried(left);
            return;
        }
        if (inSlot.isEmpty()) {
            return;
        }
        if (ItemStack.isSameItemSameComponents(inSlot, carried)) {
            // an output slot that takes nothing: add more of the same to the cursor instead
            int room = carried.getMaxStackSize() - carried.getCount();
            if (room > 0) {
                ItemStack took = h.extractItem(i, room, false);
                ItemStack grown = carried.copy();
                grown.grow(took.getCount());
                setCarried(grown);
            }
            return;
        }
        // different items: swap, but only if the whole stack comes out and the carried one fully goes in
        ItemStack sim = h.extractItem(i, inSlot.getCount(), true);
        if (sim.getCount() != inSlot.getCount()) {
            return;
        }
        ItemStack out = h.extractItem(i, inSlot.getCount(), false);
        if (!h.insertItem(i, carried.copy(), true).isEmpty()) {
            h.insertItem(i, out, false); // put it back, nothing changes
            return;
        }
        h.insertItem(i, carried.copy(), false);
        setCarried(out);
    }

    /** Number keys / offhand key over a linked slot: exchange with that hotbar slot, through insert / extract. */
    private void swap(ManagerSlot ms, int button, Player player) {
        Inventory inv = player.getInventory();
        if (button != 40 && (button < 0 || button > 8)) {
            return;
        }
        IItemHandler h = ms.getItemHandler();
        int i = ms.getSlotIndex();
        ItemStack hot = inv.getItem(button);
        ItemStack inSlot = h.getStackInSlot(i);
        if (inSlot.isEmpty()) {
            if (hot.isEmpty()) {
                return;
            }
            ItemStack rest = h.insertItem(i, hot.copy(), false);
            inv.setItem(button, rest);
            return;
        }
        ItemStack sim = h.extractItem(i, inSlot.getMaxStackSize(), true);
        if (sim.isEmpty()) {
            return;
        }
        if (hot.isEmpty()) {
            inv.setItem(button, h.extractItem(i, sim.getCount(), false));
            return;
        }
        if (sim.getCount() != inSlot.getCount()) {
            return; // cannot take all of it out: no swap
        }
        ItemStack out = h.extractItem(i, sim.getCount(), false);
        if (!h.insertItem(i, hot.copy(), true).isEmpty()) {
            h.insertItem(i, out, false);
            return;
        }
        h.insertItem(i, hot.copy(), false);
        inv.setItem(button, out);
    }

    /**
     * Shift-click. Out of a linked block: into your inventory. Out of your inventory: into the link shown in the
     * main window first, then the docked ones. Always through the storage's own insert / extract (never by
     * editing its stacks directly), so machines keep their rules and nothing is duplicated or lost.
     */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size()) {
            return ItemStack.EMPTY;
        }
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        if (slot instanceof ManagerSlot ms) {
            IItemHandler h = ms.getItemHandler();
            ItemStack sim = h.extractItem(ms.getSlotIndex(), ms.getItem().getMaxStackSize(), true);
            if (sim.isEmpty()) {
                return ItemStack.EMPTY;
            }
            ItemStack moving = sim.copy();
            int before = moving.getCount();
            moveItemStackTo(moving, playerStart, playerStart + 36, true);
            int moved = before - moving.getCount();
            if (moved <= 0) {
                return ItemStack.EMPTY;
            }
            ItemStack real = h.extractItem(ms.getSlotIndex(), moved, false);
            if (real.getCount() < moved) {
                // the storage gave less than it promised: take the difference back out of the inventory
                removeFromPlayer(player, sim, moved - real.getCount());
            }
            return ItemStack.EMPTY;
        }
        // from your inventory into the links
        ItemStack stack = slot.getItem();
        ItemStack rest = stack.copy();
        for (int li : shiftOrder()) {
            LinkInfo l = links.get(li);
            IItemHandler h = handlers.get(li);
            for (int i = 0; i < l.count && !rest.isEmpty(); i++) {
                rest = h.insertItem(i, rest, false);
            }
            if (rest.isEmpty()) {
                break;
            }
        }
        int moved = stack.getCount() - rest.getCount();
        if (moved <= 0) {
            return ItemStack.EMPTY;
        }
        stack.shrink(moved);
        slot.setChanged();
        return ItemStack.EMPTY;
    }

    /**
     * Double-click collecting never reaches into linked blocks: the server does not know which of them you
     * can see, and emptying a hidden chest by accident would be a nasty surprise.
     */
    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return !(slot instanceof ManagerSlot) && super.canTakeItemForPickAll(stack, slot);
    }

    private List<Integer> shiftOrder() {
        List<Integer> order = new ArrayList<>();
        if (focus >= 0 && focus < links.size()) {
            order.add(focus);
        }
        for (int side : new int[] {WindowManagerBlockEntity.LEFT, WindowManagerBlockEntity.RIGHT,
                WindowManagerBlockEntity.TABS}) {
            List<Integer> part = new ArrayList<>();
            for (int i = 0; i < links.size(); i++) {
                if (links.get(i).side == side && !order.contains(i)) {
                    part.add(i);
                }
            }
            part.sort((a, b) -> Integer.compare(links.get(a).rank, links.get(b).rank));
            order.addAll(part);
        }
        return order;
    }

    private void removeFromPlayer(Player player, ItemStack like, int amount) {
        for (int i = playerStart; i < playerStart + 36 && amount > 0; i++) {
            ItemStack s = slots.get(i).getItem();
            if (ItemStack.isSameItemSameComponents(s, like)) {
                int n = Math.min(amount, s.getCount());
                s.shrink(n);
                slots.get(i).setChanged();
                amount -= n;
            }
        }
    }
}
