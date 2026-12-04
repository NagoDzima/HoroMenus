package io.github.horonet.network;

import io.github.horonet.HoroNet;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Server -> player: the network overview (sneak + right-click a network block). Coverage squares as min / max
 * corner pairs, network blocks, devices with an address and devices without one.
 */
public record NetworkViewPayload(boolean active, List<BlockPos> areaCorners, List<BlockPos> nodes,
                                 List<BlockPos> online, List<BlockPos> offline) implements CustomPacketPayload {
    public static final Type<NetworkViewPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HoroNet.MODID, "network_view"));

    public static final StreamCodec<ByteBuf, NetworkViewPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, NetworkViewPayload::active,
            BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(64)), NetworkViewPayload::areaCorners,
            BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(64)), NetworkViewPayload::nodes,
            BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(512)), NetworkViewPayload::online,
            BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(512)), NetworkViewPayload::offline,
            NetworkViewPayload::new);

    public static NetworkViewPayload off() {
        return new NetworkViewPayload(false, List.of(), List.of(), List.of(), List.of());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
