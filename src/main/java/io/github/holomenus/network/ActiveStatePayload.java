package io.github.holomenus.network;

import io.github.holomenus.HoloMenus;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Server -> owner: can the GUI you have open right now be pinned (it belongs to a block),
 * is it pinned already, and which pin it is. {@code containerId} says which window this is about,
 * so the client never applies it to the wrong screen, whatever order packets arrive in.
 */
public record ActiveStatePayload(boolean pinnable, boolean pinned, long pinId, int containerId)
        implements CustomPacketPayload {
    public static final long NO_PIN = Long.MIN_VALUE;

    public static final Type<ActiveStatePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HoloMenus.MODID, "active_state"));

    public static final StreamCodec<ByteBuf, ActiveStatePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, ActiveStatePayload::pinnable,
            ByteBufCodecs.BOOL, ActiveStatePayload::pinned,
            ByteBufCodecs.VAR_LONG, ActiveStatePayload::pinId,
            ByteBufCodecs.VAR_INT, ActiveStatePayload::containerId,
            ActiveStatePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
