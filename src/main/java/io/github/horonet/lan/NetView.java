package io.github.horonet.lan;

import io.github.horonet.HoroNet;
import io.github.horonet.network.NetworkViewPayload;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Network overview: sneak + right-click any network block with an empty hand. Your client then outlines the
 * coverage squares, the network blocks and every device (green with an address, yellow without), updated as the
 * router rescans, until you do it again, walk far away or two minutes pass.
 */
@EventBusSubscriber(modid = HoroNet.MODID)
public final class NetView {
    private static final int TIMEOUT_TICKS = 20 * 120;

    private record Viewer(BlockPos router, ResourceKey<Level> dimension, long started) {}

    private static final Map<UUID, Viewer> VIEWERS = new HashMap<>();

    private NetView() {}

    public static void toggle(ServerPlayer player, RouterBlockEntity router) {
        Viewer v = VIEWERS.get(player.getUUID());
        if (v != null && v.router.equals(router.getBlockPos())) {
            stop(player);
            return;
        }
        if (!router.allows(player)) {
            player.displayClientMessage(Component.translatable("horonet.net.no_access", router.ssid()), true);
            return;
        }
        VIEWERS.put(player.getUUID(), new Viewer(router.getBlockPos(), player.level().dimension(),
                player.level().getGameTime()));
        player.level().playSound(null, router.getBlockPos(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS,
                0.7f, 1.3f);
        player.displayClientMessage(Component.translatable("horonet.net.view_on", router.ssid()), true);
        PacketDistributor.sendToPlayer(player, build(router));
    }

    private static void stop(ServerPlayer player) {
        if (VIEWERS.remove(player.getUUID()) != null) {
            PacketDistributor.sendToPlayer(player, NetworkViewPayload.off());
            player.displayClientMessage(Component.translatable("horonet.net.view_off"), true);
        }
    }

    /** After a rescan: send the fresh picture to everyone looking at this network. */
    static void refresh(RouterBlockEntity router) {
        if (VIEWERS.isEmpty() || router.getLevel() == null || router.getLevel().getServer() == null) {
            return;
        }
        NetworkViewPayload payload = null;
        for (Map.Entry<UUID, Viewer> e : VIEWERS.entrySet()) {
            if (e.getValue().router.equals(router.getBlockPos())) {
                ServerPlayer p = router.getLevel().getServer().getPlayerList().getPlayer(e.getKey());
                if (p != null) {
                    if (payload == null) {
                        payload = build(router);
                    }
                    PacketDistributor.sendToPlayer(p, payload);
                }
            }
        }
    }

    private static NetworkViewPayload build(RouterBlockEntity r) {
        List<BlockPos> corners = new ArrayList<>();
        for (int[] a : r.areas()) {
            if (corners.size() >= 62) {
                break;
            }
            corners.add(new BlockPos(a[0], a[1], a[2]));
            corners.add(new BlockPos(a[3], a[4], a[5]));
        }
        List<BlockPos> nodes = new ArrayList<>();
        nodes.add(r.getBlockPos());
        nodes.addAll(r.repeaters().subList(0, Math.min(60, r.repeaters().size())));
        List<BlockPos> online = new ArrayList<>();
        List<BlockPos> offline = new ArrayList<>();
        for (RouterBlockEntity.Device d : r.devices()) {
            (d.usable() ? online : offline).add(d.pos);
            if (online.size() + offline.size() >= 500) {
                break;
            }
        }
        return new NetworkViewPayload(true, corners, nodes, online, offline);
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 20 != 0) {
            return;
        }
        Viewer v = VIEWERS.get(player.getUUID());
        if (v == null) {
            return;
        }
        boolean gone = !player.level().dimension().equals(v.dimension)
                || player.level().getGameTime() - v.started > TIMEOUT_TICKS
                || player.distanceToSqr(Vec3.atCenterOf(v.router)) > 96 * 96
                || !(player.level().getBlockEntity(v.router) instanceof RouterBlockEntity);
        if (gone) {
            stop(player);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        VIEWERS.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        VIEWERS.clear();
    }
}
