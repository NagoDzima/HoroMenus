package io.github.horonet.lan;

import io.github.horonet.terminal.HoroRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Repeaters, DHCP and DNS servers: they only need to be found by the router, so they just register their spot. */
public class NetNodeBlockEntity extends BlockEntity {
    public NetNodeBlockEntity(BlockPos pos, BlockState state) {
        super(HoroRegistry.NET_NODE_BE.get(), pos, state);
    }

    public NetIndex.Kind kind() {
        return getBlockState().getBlock() instanceof NetBlock nb ? nb.kind : NetIndex.Kind.REPEATER;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null) {
            NetIndex.add(level, kind(), worldPosition);
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level != null) {
            NetIndex.remove(level, kind(), worldPosition);
        }
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        if (level != null) {
            NetIndex.remove(level, kind(), worldPosition);
        }
    }
}
