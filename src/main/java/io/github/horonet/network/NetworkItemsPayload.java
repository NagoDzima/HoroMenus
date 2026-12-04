package io.github.horonet.network;

import io.github.horonet.HoroNet;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * Server -> player: what the network's storages hold (one stack per kind of item, plus how many), sent while you
 * use a crafting station inside a network you may use, so recipe fill knows what it can pull.
 */
public record NetworkItemsPayload(List<ItemStack> items, List<Integer> counts) implements CustomPacketPayload {
    public static final int MAX = 1024;

    public static final Type<NetworkItemsPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HoroNet.MODID, "network_items"));

    public static final StreamCodec<RegistryFriendlyByteBuf, NetworkItemsPayload> STREAM_CODEC = StreamCodec.composite(
            ItemStack.STREAM_CODEC.apply(ByteBufCodecs.list(MAX)), NetworkItemsPayload::items,
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(MAX)), NetworkItemsPayload::counts,
            NetworkItemsPayload::new);

    public static NetworkItemsPayload empty() {
        return new NetworkItemsPayload(List.of(), List.of());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
