package io.github.horonet.lan;

import io.github.horonet.Config;
import io.github.horonet.network.ServiceActionPayload;
import io.github.horonet.network.ServiceSyncPayload;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/** The DHCP and DNS server screens: what they show and every change they ask for (owner of the network only). */
public final class NetServices {
    private static final Map<UUID, Long> LAST = new HashMap<>();

    private NetServices() {}

    public static void open(ServerPlayer player, NetNodeBlockEntity node, RouterBlockEntity router) {
        router.claimIfUnowned(player);
        if (!router.allows(player)) {
            player.displayClientMessage(Component.translatable("horonet.net.no_access", router.ssid()), true);
            return;
        }
        router.scan();
        PacketDistributor.sendToPlayer(player, sync(player, node, router));
    }

    static ServiceSyncPayload sync(ServerPlayer player, NetNodeBlockEntity n, RouterBlockEntity r) {
        boolean dhcp = n.kind() == NetIndex.Kind.DHCP;
        List<ServiceSyncPayload.Row> entries = new ArrayList<>();
        List<ServiceSyncPayload.Row> suggestions = new ArrayList<>();
        if (dhcp) {
            for (RouterBlockEntity.Device d : r.devices()) {
                if (d.ip >= n.poolStart && d.ip <= n.poolEnd && entries.size() < 256) {
                    entries.add(new ServiceSyncPayload.Row(d.ip, BuiltInRegistries.BLOCK.get(d.block).getName().getString()));
                }
            }
        } else {
            n.records.forEach((ip, name) -> entries.add(new ServiceSyncPayload.Row(ip, name)));
            for (RouterBlockEntity.Device d : r.devices()) {
                if (d.ip > 0 && !n.records.containsKey(d.ip) && suggestions.size() < 256) {
                    suggestions.add(new ServiceSyncPayload.Row(d.ip, r.suggestedName(d)));
                }
            }
        }
        boolean linked = n.ip > 0 && n.ip == (dhcp ? r.dhcpIp() : r.dnsIp());
        return new ServiceSyncPayload(n.getBlockPos(), dhcp ? 0 : 1, r.isOwner(player), r.ssid(), r.subnet(), n.ip,
                n.enabled, n.poolStart, n.poolEnd, linked, entries, suggestions);
    }

    public static void handle(ServerPlayer player, ServiceActionPayload a) {
        long now = player.level().getGameTime();
        Long last = LAST.get(player.getUUID());
        if (last != null && now - last < 3 && now >= last) {
            return; // flood guard
        }
        LAST.put(player.getUUID(), now);
        if (!player.level().isLoaded(a.pos()) || !(player.level().getBlockEntity(a.pos()) instanceof NetNodeBlockEntity n)
                || n.kind() == NetIndex.Kind.REPEATER) {
            return;
        }
        RouterBlockEntity r = NetIndex.covering(player.level(), a.pos());
        double range = Config.SERVER.openRange.get();
        if (r == null || player.distanceToSqr(Vec3.atCenterOf(a.pos())) > range * range || !r.allows(player)) {
            return;
        }
        if (r.isOwner(player)) {
            String text = a.text() == null ? "" : a.text().strip();
            switch (a.action()) {
                case ServiceActionPayload.SET_IP -> {
                    if (a.a() != 0 && (a.a() < 2 || a.a() > 254)) {
                        player.displayClientMessage(Component.translatable("horonet.net.service_ip_range"), true);
                    } else if (a.a() != 0 && r.ipTaken(a.a(), n)) {
                        player.displayClientMessage(Component.translatable("horonet.net.ip_taken", r.address(a.a())), true);
                    } else {
                        n.ip = a.a();
                        n.setChanged();
                    }
                }
                case ServiceActionPayload.SET_ENABLED -> {
                    n.enabled = a.a() != 0;
                    n.setChanged();
                }
                case ServiceActionPayload.SET_POOL -> {
                    int from = a.a();
                    int to = a.b();
                    if (from < RouterBlockEntity.FIRST_DEVICE_IP || to > 254 || from > to) {
                        player.displayClientMessage(Component.translatable("horonet.net.pool_bad"), true);
                    } else {
                        n.poolStart = from;
                        n.poolEnd = to;
                        n.setChanged();
                    }
                }
                case ServiceActionPayload.DNS_ADD -> {
                    String name = text.toLowerCase();
                    if (a.a() < 2 || a.a() > 254 || !name.matches("[a-z0-9][a-z0-9-]{0,23}")) {
                        player.displayClientMessage(Component.translatable("horonet.net.record_bad"), true);
                    } else if (n.records.entrySet().stream().anyMatch(e -> e.getValue().equals(name) && e.getKey() != a.a())) {
                        player.displayClientMessage(Component.translatable("horonet.net.host_taken", name), true);
                    } else if (n.records.size() < 256 || n.records.containsKey(a.a())) {
                        n.records.put(a.a(), name);
                        n.setChanged();
                    }
                }
                case ServiceActionPayload.DNS_REMOVE -> {
                    if (n.records.remove(a.a()) != null) {
                        n.setChanged();
                    }
                }
                default -> { }
            }
            r.scan();
        }
        PacketDistributor.sendToPlayer(player, sync(player, n, r));
    }
}
