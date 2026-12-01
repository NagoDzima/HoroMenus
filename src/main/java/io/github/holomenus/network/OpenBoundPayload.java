package io.github.holomenus.network;

import io.github.holomenus.HoloMenus;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Client -> server: E was pressed near your Window Manager, open it instead of the inventory. */
public record OpenBoundPayload() implements CustomPacketPayload {
    public static final OpenBoundPayload INSTANCE = new OpenBoundPayload();
    public static final Type<OpenBoundPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HoloMenus.MODID, "open_bound"));
    public static final StreamCodec<ByteBuf, OpenBoundPayload> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
