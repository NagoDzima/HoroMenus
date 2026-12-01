package io.github.holomenus.manager;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Window Manager's memory: which blocks are linked (in link order = slot order of its menu) and how the
 * player laid them out (side: tabs / left dock / right dock, and the order inside that place).
 */
public class WindowManagerBlockEntity extends BlockEntity {
    public static final int TABS = 0;
    public static final int LEFT = 1;
    public static final int RIGHT = 2;

    /** One linked block. */
    public static final class Link {
        public final BlockPos pos;
        public int side;
        public int rank;

        Link(BlockPos pos, int side, int rank) {
            this.pos = pos;
            this.side = side;
            this.rank = rank;
        }
    }

    private final List<Link> links = new ArrayList<>();
    /** Changes whenever links are added or removed: open menus built from an older list close. */
    private int revision;

    public WindowManagerBlockEntity(BlockPos pos, BlockState state) {
        super(HoloRegistry.WINDOW_MANAGER_BE.get(), pos, state);
    }

    public List<Link> links() {
        return links;
    }

    public int revision() {
        return revision;
    }

    public boolean isLinked(BlockPos pos) {
        return indexOf(pos) >= 0;
    }

    public int indexOf(BlockPos pos) {
        for (int i = 0; i < links.size(); i++) {
            if (links.get(i).pos.equals(pos)) {
                return i;
            }
        }
        return -1;
    }

    public void link(BlockPos pos) {
        int rank = 0;
        for (Link l : links) {
            if (l.side == TABS) {
                rank = Math.max(rank, l.rank + 1);
            }
        }
        links.add(new Link(pos.immutable(), TABS, rank));
        revision++;
        setChanged();
    }

    public void unlink(BlockPos pos) {
        int i = indexOf(pos);
        if (i >= 0) {
            links.remove(i);
            revision++;
            setChanged();
        }
    }

    /** Layout from the screen: one side and rank per link (ignored if it does not match the links). */
    public void applyLayout(List<Integer> sides, List<Integer> ranks) {
        if (sides.size() != links.size() || ranks.size() != links.size()) {
            return;
        }
        for (int i = 0; i < links.size(); i++) {
            int side = sides.get(i);
            links.get(i).side = side == LEFT || side == RIGHT ? side : TABS;
            links.get(i).rank = Math.max(0, Math.min(255, ranks.get(i)));
        }
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ListTag list = new ListTag();
        for (Link l : links) {
            CompoundTag t = new CompoundTag();
            t.putLong("pos", l.pos.asLong());
            t.putInt("side", l.side);
            t.putInt("rank", l.rank);
            list.add(t);
        }
        tag.put("links", list);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        links.clear();
        ListTag list = tag.getList("links", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size() && links.size() < 64; i++) {
            CompoundTag t = list.getCompound(i);
            BlockPos p = BlockPos.of(t.getLong("pos"));
            if (indexOf(p) < 0 && !p.equals(getBlockPos())) { // no duplicates, never itself
                int side = t.getInt("side");
                links.add(new Link(p, side == LEFT || side == RIGHT ? side : TABS, Math.max(0, t.getInt("rank"))));
            }
        }
        revision++;
    }
}
