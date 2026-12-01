package io.github.holomenus.network;

import io.github.holomenus.HoloMenus;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Client -> server: pin / unpin / switch to a pinned window. */
public record PinActionPayload(int action, long pinId) implements CustomPacketPayload {
    /** Pin or unpin the GUI that is open right now. */
    public static final int TOGGLE_ACTIVE = 0;
    /** Make a pinned window the active (real) one. */
    public static final int ACTIVATE = 1;
    /** Remove a pinned window. */
    public static final int UNPIN = 2;

    public static final Type<PinActionPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HoloMenus.MODID, "pin_action"));

    public static final StreamCodec<ByteBuf, PinActionPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, PinActionPayload::action,
            ByteBufCodecs.VAR_LONG, PinActionPayload::pinId,
            PinActionPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
