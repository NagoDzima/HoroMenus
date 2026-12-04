package io.github.horonet.lan;

import io.github.horonet.terminal.HoroRegistry;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Repeaters, DHCP and DNS servers. Servers are configured like real ones: their own address in the network,
 * a DHCP address pool (and an on / off switch), DNS name records. A server only works when the router points to
 * its address.
 */
public class NetNodeBlockEntity extends BlockEntity {
    /** This server's own address (last part), 0 = not set. */
    int ip;
    /** DHCP: handing out addresses. */
    boolean enabled = true;
    /** DHCP: the addresses it hands out (last parts). */
    int poolStart = 100;
    int poolEnd = 199;
    /** DNS: address (last part) -> name. */
    final Map<Integer, String> records = new LinkedHashMap<>();

    public NetNodeBlockEntity(BlockPos pos, BlockState state) {
        super(HoroRegistry.NET_NODE_BE.get(), pos, state);
    }

    public NetIndex.Kind kind() {
        return getBlockState().getBlock() instanceof NetBlock nb ? nb.kind : NetIndex.Kind.REPEATER;
    }

    public int ip() {
        return ip;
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

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("ip", ip);
        tag.putBoolean("enabled", enabled);
        tag.putInt("poolStart", poolStart);
        tag.putInt("poolEnd", poolEnd);
        CompoundTag recs = new CompoundTag();
        records.forEach((k, v) -> recs.putString(String.valueOf(k), v));
        tag.put("records", recs);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        int v = tag.getInt("ip");
        ip = v >= 2 && v <= 254 ? v : 0;
        enabled = !tag.contains("enabled") || tag.getBoolean("enabled");
        poolStart = tag.contains("poolStart") ? clamp(tag.getInt("poolStart")) : 100;
        poolEnd = tag.contains("poolEnd") ? clamp(tag.getInt("poolEnd")) : 199;
        if (poolEnd < poolStart) {
            poolEnd = poolStart;
        }
        records.clear();
        CompoundTag recs = tag.getCompound("records");
        for (String k : recs.getAllKeys()) {
            try {
                int a = Integer.parseInt(k);
                if (a >= 2 && a <= 254 && records.size() < 256) {
                    records.put(a, RouterBlockEntity.cleanHost(recs.getString(k)));
                }
            } catch (NumberFormatException ignored) {
                // a broken record is dropped
            }
        }
    }

    private static int clamp(int v) {
        return Math.max(RouterBlockEntity.FIRST_DEVICE_IP, Math.min(254, v));
    }
}
