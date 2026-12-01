package io.github.holomenus.network;

import io.github.holomenus.HoloMenus;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server -> linking player: linking mode on / off, the manager and everything linked to it (for outlines). */
public record LinkSessionPayload(boolean active, BlockPos manager, List<BlockPos> links) implements CustomPacketPayload {
    public static final Type<LinkSessionPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HoloMenus.MODID, "link_session"));

    public static final StreamCodec<ByteBuf, LinkSessionPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, LinkSessionPayload::active,
            BlockPos.STREAM_CODEC, LinkSessionPayload::manager,
            BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(64)), LinkSessionPayload::links,
            LinkSessionPayload::new);

    public static LinkSessionPayload off() {
        return new LinkSessionPayload(false, BlockPos.ZERO, List.of());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
