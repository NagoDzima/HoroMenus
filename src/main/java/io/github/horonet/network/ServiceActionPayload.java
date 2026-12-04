package io.github.horonet.network;

import io.github.horonet.HoroNet;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Client -> server: one change on a DHCP / DNS server screen (checked on the server). */
public record ServiceActionPayload(BlockPos pos, int action, int a, int b, String text) implements CustomPacketPayload {
    public static final int SET_IP = 0;
    public static final int SET_ENABLED = 1;
    public static final int SET_POOL = 2;
    public static final int DNS_ADD = 3;
    public static final int DNS_REMOVE = 4;

    public static final Type<ServiceActionPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HoroNet.MODID, "service_action"));

    public static final StreamCodec<ByteBuf, ServiceActionPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, ServiceActionPayload::pos,
            ByteBufCodecs.VAR_INT, ServiceActionPayload::action,
            ByteBufCodecs.VAR_INT, ServiceActionPayload::a,
            ByteBufCodecs.VAR_INT, ServiceActionPayload::b,
            ByteBufCodecs.stringUtf8(32), ServiceActionPayload::text,
            ServiceActionPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
