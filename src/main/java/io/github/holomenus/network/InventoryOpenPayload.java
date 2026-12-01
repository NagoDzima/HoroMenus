package io.github.holomenus.network;

import io.github.holomenus.HoloMenus;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Client -> server: the player opened / closed their own inventory screen (E).
 * Vanilla never tells the server about this, so we have to.
 */
public record InventoryOpenPayload(boolean open) implements CustomPacketPayload {
    public static final Type<InventoryOpenPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HoloMenus.MODID, "inventory_open"));

    public static final StreamCodec<ByteBuf, InventoryOpenPayload> STREAM_CODEC =
            ByteBufCodecs.BOOL.map(InventoryOpenPayload::new, InventoryOpenPayload::open);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
