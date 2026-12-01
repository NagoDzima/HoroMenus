package io.github.holomenus.network;

import io.github.holomenus.HoloMenus;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server -> owner: the Window Manager you use as your inventory (if any), and how far E reaches it. */
public record BoundManagerPayload(boolean bound, BlockPos pos, ResourceLocation dimension, double range)
        implements CustomPacketPayload {
    public static final Type<BoundManagerPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HoloMenus.MODID, "bound_manager"));

    public static final StreamCodec<ByteBuf, BoundManagerPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, BoundManagerPayload::bound,
            BlockPos.STREAM_CODEC, BoundManagerPayload::pos,
            ResourceLocation.STREAM_CODEC, BoundManagerPayload::dimension,
            ByteBufCodecs.DOUBLE, BoundManagerPayload::range,
            BoundManagerPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
