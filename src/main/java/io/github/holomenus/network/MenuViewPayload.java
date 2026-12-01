package io.github.holomenus.network;

import io.github.holomenus.HoloMenus;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Server -> watchers: the windows player #entityId has open, for the hologram:
 * first the real open window, then their pinned ones. open = false: all closed.
 */
public record MenuViewPayload(int entityId, boolean open, List<MenuSnapshot> snapshots) implements CustomPacketPayload {

    public static final Type<MenuViewPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HoloMenus.MODID, "menu_view"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MenuViewPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, MenuViewPayload::entityId,
            ByteBufCodecs.BOOL, MenuViewPayload::open,
            MenuSnapshot.STREAM_CODEC.apply(ByteBufCodecs.list(16)), MenuViewPayload::snapshots,
            MenuViewPayload::new);

    public static MenuViewPayload closed(int entityId) {
        return new MenuViewPayload(entityId, false, List.of());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
