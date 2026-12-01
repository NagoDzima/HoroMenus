package io.github.holomenus.network;

import io.github.holomenus.HoloMenus;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/**
 * Everything needed to draw a menu without having it open:
 * type, title, slots with items, and furnace progress.
 *
 * @param burn smelting arrow progress 0..1, or -1 if this is not a furnace
 * @param lit  flame progress 0..1, or -1 if the furnace is not burning
 */
public record MenuSnapshot(ResourceLocation type, Component title, List<SlotView> slots, float burn, float lit) {

    public static final ResourceLocation NONE = ResourceLocation.fromNamespaceAndPath(HoloMenus.MODID, "none");
    public static final MenuSnapshot EMPTY = new MenuSnapshot(NONE, Component.empty(), List.of(), -1f, -1f);

    public static final StreamCodec<RegistryFriendlyByteBuf, MenuSnapshot> STREAM_CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC, MenuSnapshot::type,
            ComponentSerialization.TRUSTED_STREAM_CODEC, MenuSnapshot::title,
            SlotView.STREAM_CODEC.apply(ByteBufCodecs.list(1024)), MenuSnapshot::slots,
            ByteBufCodecs.FLOAT, MenuSnapshot::burn,
            ByteBufCodecs.FLOAT, MenuSnapshot::lit,
            MenuSnapshot::new);

    public boolean sameAs(MenuSnapshot o) {
        if (!type.equals(o.type) || burn != o.burn || lit != o.lit || !title.equals(o.title)
                || slots.size() != o.slots.size()) {
            return false;
        }
        for (int i = 0; i < slots.size(); i++) {
            if (!slots.get(i).sameAs(o.slots.get(i))) {
                return false;
            }
        }
        return true;
    }
}
