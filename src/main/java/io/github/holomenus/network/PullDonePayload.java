package io.github.holomenus.network;

import io.github.holomenus.HoloMenus;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Server -> client: the pull is finished (inventory changes were sent right before this packet).
 *
 * @param pins pinned windows items were taken from, for a short highlight of their tabs
 */
public record PullDonePayload(int token, List<Long> pins) implements CustomPacketPayload {
    public static final Type<PullDonePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HoloMenus.MODID, "pull_done"));

    public static final StreamCodec<ByteBuf, PullDonePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, PullDonePayload::token,
            ByteBufCodecs.VAR_LONG.apply(ByteBufCodecs.list(64)), PullDonePayload::pins,
            PullDonePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
