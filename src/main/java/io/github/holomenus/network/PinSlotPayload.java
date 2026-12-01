package io.github.holomenus.network;

import io.github.holomenus.HoloMenus;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Client -> server: a click on a slot of a pinned (not open) window.
 * The item goes to / comes from the cursor of the window that IS open.
 *
 * @param button 0 = left, 1 = right
 */
public record PinSlotPayload(long pinId, int slot, int button, boolean shift) implements CustomPacketPayload {
    public static final Type<PinSlotPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HoloMenus.MODID, "pin_slot"));

    public static final StreamCodec<ByteBuf, PinSlotPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, PinSlotPayload::pinId,
            ByteBufCodecs.VAR_INT, PinSlotPayload::slot,
            ByteBufCodecs.VAR_INT, PinSlotPayload::button,
            ByteBufCodecs.BOOL, PinSlotPayload::shift,
            PinSlotPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
