package io.github.holomenus.network;

import io.github.holomenus.HoloMenus;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Client -> server: the layout you arranged in a Window Manager (one side and rank per link). */
public record ManagerLayoutPayload(int containerId, List<Integer> sides, List<Integer> ranks)
        implements CustomPacketPayload {
    public static final Type<ManagerLayoutPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HoloMenus.MODID, "manager_layout"));

    public static final StreamCodec<ByteBuf, ManagerLayoutPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ManagerLayoutPayload::containerId,
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(64)), ManagerLayoutPayload::sides,
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(64)), ManagerLayoutPayload::ranks,
            ManagerLayoutPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
