package io.github.holomenus.network;

import io.github.holomenus.HoloMenus;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * Client -> server: "JEI / EMI wants to fill this recipe, bring what is missing from my pinned storages".
 *
 * @param token  echoed back in {@link PullDonePayload}
 * @param sets   how many crafts to prepare (1, or up to 64 for shift / max transfer)
 * @param inputs one entry per recipe input; each entry lists the items that are accepted there
 */
public record PullRequestPayload(int token, int sets, List<List<ItemStack>> inputs) implements CustomPacketPayload {
    public static final int MAX_INPUTS = 81;
    public static final int MAX_ALTERNATIVES = 256;

    public static final Type<PullRequestPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HoloMenus.MODID, "pull_request"));

    public static final StreamCodec<RegistryFriendlyByteBuf, PullRequestPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, PullRequestPayload::token,
            ByteBufCodecs.VAR_INT, PullRequestPayload::sets,
            ItemStack.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_ALTERNATIVES)).apply(ByteBufCodecs.list(MAX_INPUTS)),
            PullRequestPayload::inputs,
            PullRequestPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
