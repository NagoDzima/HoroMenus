package io.github.horonet.network;

import io.github.horonet.HoroNet;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Server -> player: a DHCP or DNS server's settings screen. kind 0 = DHCP, 1 = DNS. entries: DHCP leases
 * (address, device) or DNS records (address, name); suggestions: DNS only, devices that have no name yet.
 */
public record ServiceSyncPayload(BlockPos pos, int kind, boolean owner, String ssid, String subnet, int ip,
                                 boolean enabled, int poolStart, int poolEnd, boolean linked,
                                 List<Row> entries, List<Row> suggestions) implements CustomPacketPayload {
    public record Row(int ip, String text) {}

    public static final Type<ServiceSyncPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HoroNet.MODID, "service_sync"));

    public static final StreamCodec<FriendlyByteBuf, ServiceSyncPayload> STREAM_CODEC =
            StreamCodec.of((buf, p) -> p.write(buf), ServiceSyncPayload::read);

    private void write(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        buf.writeVarInt(kind);
        buf.writeBoolean(owner);
        buf.writeUtf(ssid, 32);
        buf.writeUtf(subnet, 16);
        buf.writeVarInt(ip);
        buf.writeBoolean(enabled);
        buf.writeVarInt(poolStart);
        buf.writeVarInt(poolEnd);
        buf.writeBoolean(linked);
        rows(buf, entries);
        rows(buf, suggestions);
    }

    private static void rows(FriendlyByteBuf buf, List<Row> rows) {
        int n = Math.min(256, rows.size());
        buf.writeVarInt(n);
        for (int i = 0; i < n; i++) {
            buf.writeVarInt(rows.get(i).ip());
            buf.writeUtf(rows.get(i).text(), 64);
        }
    }

    private static List<Row> rows(FriendlyByteBuf buf) {
        int n = buf.readVarInt();
        if (n > 256) {
            throw new io.netty.handler.codec.DecoderException("too many rows");
        }
        List<Row> out = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            out.add(new Row(buf.readVarInt(), buf.readUtf(64)));
        }
        return out;
    }

    private static ServiceSyncPayload read(FriendlyByteBuf buf) {
        return new ServiceSyncPayload(buf.readBlockPos(), buf.readVarInt(), buf.readBoolean(), buf.readUtf(32),
                buf.readUtf(16), buf.readVarInt(), buf.readBoolean(), buf.readVarInt(), buf.readVarInt(),
                buf.readBoolean(), rows(buf), rows(buf));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
