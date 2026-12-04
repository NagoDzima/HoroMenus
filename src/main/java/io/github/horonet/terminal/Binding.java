package io.github.horonet.terminal;

import io.github.horonet.Config;
import io.github.horonet.HoroNet;
import io.github.horonet.network.BoundManagerPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * "Use as my inventory": a player can choose one Window Manager; while near it, E opens that manager instead of
 * the plain inventory (Shift + E still opens the normal one). Remembered on the player, also across deaths.
 */
@EventBusSubscriber(modid = HoroNet.MODID)
public final class Binding {
    private static final String KEY = "horonet_bound_manager";
    private static final java.util.Map<java.util.UUID, Integer> LAST_OPEN = new java.util.HashMap<>();

    private Binding() {}

    public static void toggle(ServerPlayer player, BlockPos manager) {
        CompoundTag data = player.getPersistentData();
        CompoundTag bound = data.getCompound(KEY);
        boolean same = bound.contains("pos") && BlockPos.of(bound.getLong("pos")).equals(manager)
                && player.level().dimension().location().toString().equals(bound.getString("dim"));
        if (same) {
            data.remove(KEY);
            player.displayClientMessage(Component.translatable("horonet.bind.off"), true);
        } else {
            CompoundTag t = new CompoundTag();
            t.putLong("pos", manager.asLong());
            t.putString("dim", player.level().dimension().location().toString());
            data.put(KEY, t);
            player.displayClientMessage(Component.translatable("horonet.bind.on"), true);
        }
        sync(player);
    }

    /** E was pressed near the bound manager: open it (the client already checked it is close enough). */
    public static void openBound(ServerPlayer player) {
        int now = player.getServer() != null ? player.getServer().getTickCount() : player.tickCount;
        Integer last = LAST_OPEN.get(player.getUUID());
        if (player.isDeadOrDying() || (last != null && now - last < 5 && now >= last)) {
            return; // spam / dead
        }
        LAST_OPEN.put(player.getUUID(), now);
        CompoundTag bound = player.getPersistentData().getCompound(KEY);
        if (!bound.contains("pos") || player.isSpectator()
                || !player.level().dimension().location().toString().equals(bound.getString("dim"))) {
            refuse(player);
            return;
        }
        BlockPos pos = BlockPos.of(bound.getLong("pos"));
        double range = Config.SERVER.openRange.get();
        if (player.distanceToSqr(Vec3.atCenterOf(pos)) > range * range || !player.level().isLoaded(pos)) {
            player.displayClientMessage(Component.translatable("horonet.bind.too_far"), true);
            refuse(player);
            return;
        }
        if (!(player.level().getBlockEntity(pos) instanceof TerminalBlockEntity)) {
            player.getPersistentData().remove(KEY); // the manager is gone
            player.displayClientMessage(Component.translatable("horonet.bind.gone"), true);
            sync(player);
            refuse(player);
            return;
        }
        if (player.containerMenu instanceof ManagerMenu) {
            return; // already open (E pressed twice)
        }
        ManagerMenu.open(player, pos);
    }

    private static void refuse(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, io.github.horonet.network.OpenBoundPayload.INSTANCE);
    }

    public static void sync(ServerPlayer player) {
        CompoundTag bound = player.getPersistentData().getCompound(KEY);
        boolean has = bound.contains("pos");
        ResourceLocation dim = has ? ResourceLocation.tryParse(bound.getString("dim")) : null;
        PacketDistributor.sendToPlayer(player, new BoundManagerPayload(has && dim != null,
                has ? BlockPos.of(bound.getLong("pos")) : BlockPos.ZERO,
                dim != null ? dim : ResourceLocation.withDefaultNamespace("overworld"),
                Config.SERVER.openRange.get()));
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            sync(player);
            // new players get the guide book once
            CompoundTag data = player.getPersistentData();
            if (!data.getBoolean("horonet_manual_given")) {
                data.putBoolean("horonet_manual_given", true);
                ItemStack book = new ItemStack(HoroRegistry.MANUAL.get());
                if (!player.getInventory().add(book)) {
                    player.drop(book, false);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        LAST_OPEN.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        CompoundTag old = event.getOriginal().getPersistentData();
        if (old.contains(KEY)) {
            event.getEntity().getPersistentData().put(KEY, old.getCompound(KEY).copy());
        }
        if (old.getBoolean("horonet_manual_given")) {
            event.getEntity().getPersistentData().putBoolean("horonet_manual_given", true);
        }
    }
}
