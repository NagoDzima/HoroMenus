package io.github.holomenus.network;

import io.github.holomenus.HoloMenus;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server -> owner: live contents of one of your pinned windows (pinId = block position), or its removal. */
public record PinViewPayload(long pinId, boolean open, MenuSnapshot snapshot) implements CustomPacketPayload {

    public static final Type<PinViewPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HoloMenus.MODID, "pin_view"));

    public static final StreamCodec<RegistryFriendlyByteBuf, PinViewPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, PinViewPayload::pinId,
            ByteBufCodecs.BOOL, PinViewPayload::open,
            MenuSnapshot.STREAM_CODEC, PinViewPayload::snapshot,
            PinViewPayload::new);

    public static PinViewPayload closed(long pinId) {
        return new PinViewPayload(pinId, false, MenuSnapshot.EMPTY);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
