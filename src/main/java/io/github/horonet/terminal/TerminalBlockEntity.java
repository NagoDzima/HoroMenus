package io.github.horonet.terminal;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Network Terminal. It keeps no data of its own: it shows the devices of the network it stands in, and
 * that network's router remembers the layout. (Old Window Manager data, if any, is simply ignored.)
 */
public class TerminalBlockEntity extends BlockEntity {
    /** Terminal layout places of a device. */
    public static final int TABS = 0;
    public static final int LEFT = 1;
    public static final int RIGHT = 2;

    public TerminalBlockEntity(BlockPos pos, BlockState state) {
        super(HoroRegistry.TERMINAL_BE.get(), pos, state);
    }
}
