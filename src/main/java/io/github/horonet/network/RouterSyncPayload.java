package io.github.horonet.network;

import io.github.horonet.HoroNet;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server -> player: everything the router settings screen shows. */
public record RouterSyncPayload(BlockPos router, boolean owner, String ssid, String subnet, String ownerName,
                                boolean open, boolean dhcp, boolean dns, int repeaters, int coverage,
                                List<String> allowed, List<Entry> devices, int dhcpIp, int dnsIp, int dhcpState,
                                int dnsState) implements CustomPacketPayload {
    /** One device row. */
    public record Entry(BlockPos pos, ResourceLocation block, int ip, String host, boolean include, boolean terminal,
                        boolean storage) {}

    public static final Type<RouterSyncPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HoroNet.MODID, "router_sync"));

    public static final StreamCodec<FriendlyByteBuf, RouterSyncPayload> STREAM_CODEC =
            StreamCodec.of((buf, p) -> p.write(buf), RouterSyncPayload::read);

    private void write(FriendlyByteBuf buf) {
        buf.writeBlockPos(router);
        buf.writeBoolean(owner);
        buf.writeUtf(ssid, 32);
        buf.writeUtf(subnet, 16);
        buf.writeUtf(ownerName, 32);
        buf.writeBoolean(open);
        buf.writeBoolean(dhcp);
        buf.writeBoolean(dns);
        buf.writeVarInt(repeaters);
        buf.writeVarInt(coverage);
        buf.writeVarInt(allowed.size());
        for (String s : allowed) {
            buf.writeUtf(s, 32);
        }
        buf.writeVarInt(devices.size());
        for (Entry e : devices) {
            buf.writeBlockPos(e.pos());
            buf.writeResourceLocation(e.block());
            buf.writeVarInt(e.ip());
            buf.writeUtf(e.host(), 32);
            buf.writeBoolean(e.include());
            buf.writeBoolean(e.terminal());
            buf.writeBoolean(e.storage());
        }
        buf.writeVarInt(dhcpIp);
        buf.writeVarInt(dnsIp);
        buf.writeVarInt(dhcpState);
        buf.writeVarInt(dnsState);
    }

    private static RouterSyncPayload read(FriendlyByteBuf buf) {
        BlockPos router = buf.readBlockPos();
        boolean owner = buf.readBoolean();
        String ssid = buf.readUtf(32);
        String subnet = buf.readUtf(16);
        String ownerName = buf.readUtf(32);
        boolean open = buf.readBoolean();
        boolean dhcp = buf.readBoolean();
        boolean dns = buf.readBoolean();
        int repeaters = buf.readVarInt();
        int coverage = buf.readVarInt();
        int na = Math.min(64, buf.readVarInt());
        List<String> allowed = new ArrayList<>(na);
        for (int i = 0; i < na; i++) {
            allowed.add(buf.readUtf(32));
        }
        int nd = Math.min(512, buf.readVarInt());
        List<Entry> devices = new ArrayList<>(nd);
        for (int i = 0; i < nd; i++) {
            devices.add(new Entry(buf.readBlockPos(), buf.readResourceLocation(), buf.readVarInt(), buf.readUtf(32),
                    buf.readBoolean(), buf.readBoolean(), buf.readBoolean()));
        }
        return new RouterSyncPayload(router, owner, ssid, subnet, ownerName, open, dhcp, dns, repeaters, coverage,
                allowed, devices, buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
