package io.github.horonet.lan;

import io.github.horonet.HoroNet;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * Where the network blocks of each dimension are (server only, filled as their chunks load). Finding the network
 * that covers a position only has to look at the few routers of that dimension, never at the world.
 */
@EventBusSubscriber(modid = HoroNet.MODID)
public final class NetIndex {
    public enum Kind { ROUTER, REPEATER, DHCP, DNS }

    private static final Map<ResourceKey<Level>, EnumMap<Kind, Set<BlockPos>>> MAP = new HashMap<>();

    private NetIndex() {}

    static void add(Level level, Kind kind, BlockPos pos) {
        if (!level.isClientSide) {
            set(level, kind).add(pos.immutable());
        }
    }

    static void remove(Level level, Kind kind, BlockPos pos) {
        if (!level.isClientSide) {
            set(level, kind).remove(pos);
        }
    }

    static Set<BlockPos> get(Level level, Kind kind) {
        return set(level, kind);
    }

    private static Set<BlockPos> set(Level level, Kind kind) {
        return MAP.computeIfAbsent(level.dimension(), k -> new EnumMap<>(Kind.class))
                .computeIfAbsent(kind, k -> new HashSet<>());
    }

    /** The network whose coverage contains this position (the first one found), or null. */
    @Nullable
    public static RouterBlockEntity covering(Level level, BlockPos pos) {
        RouterBlockEntity best = null;
        long bestDist = Long.MAX_VALUE;
        for (BlockPos r : Set.copyOf(get(level, Kind.ROUTER))) {
            if (level.isLoaded(r) && level.getBlockEntity(r) instanceof RouterBlockEntity router && router.covers(pos)) {
                long dist = (long) r.distManhattan(pos) * 1_000_000_000L + (r.asLong() & 0x3FFFFFFFL);
                if (dist < bestDist) { // the nearest router wins (ties: always the same one)
                    best = router;
                    bestDist = dist;
                }
            }
        }
        return best;
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        MAP.clear();
    }
}
