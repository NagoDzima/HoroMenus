package io.github.holomenus.manager;

import io.github.holomenus.Config;
import io.github.holomenus.HoloMenus;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.joml.Vector3f;

/**
 * Linking mode. Sneak + right-click a Window Manager with an empty hand to start it; then every right-click on a
 * block with an item storage links it (or unlinks it again), with a gold beam of particles between the two.
 * While the mode is on you see faint beams to everything already linked. Sneak + right-click the manager
 * again (or walk away, or wait a minute) to finish.
 */
@EventBusSubscriber(modid = HoloMenus.MODID)
public final class Linking {
    private static final DustParticleOptions GOLD = new DustParticleOptions(new Vector3f(1f, 0.78f, 0.25f), 0.9f);
    private static final DustParticleOptions FAINT = new DustParticleOptions(new Vector3f(1f, 0.85f, 0.45f), 0.5f);
    private static final DustParticleOptions RED = new DustParticleOptions(new Vector3f(0.85f, 0.25f, 0.2f), 0.9f);
    private static final int TIMEOUT_TICKS = 20 * 60;

    private record Session(BlockPos manager, ResourceKey<Level> dimension, long started) {}

    private static final Map<UUID, Session> SESSIONS = new HashMap<>();

    private Linking() {}

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(event.getLevel() instanceof ServerLevel level)
                || player.isSpectator()) {
            return;
        }
        BlockPos pos = event.getPos();
        Session session = SESSIONS.get(player.getUUID());
        boolean onManager = level.getBlockEntity(pos) instanceof WindowManagerBlockEntity;

        // sneak + empty hand on a manager: start / finish
        if (onManager && player.isShiftKeyDown() && player.getMainHandItem().isEmpty()
                && player.getOffhandItem().isEmpty()) {
            cancel(event);
            if (event.getHand() != InteractionHand.MAIN_HAND) {
                return;
            }
            if (session != null && session.manager.equals(pos)) {
                finish(player, true);
            } else {
                SESSIONS.put(player.getUUID(), new Session(pos.immutable(), level.dimension(), level.getGameTime()));
                if (level.getBlockEntity(pos) instanceof WindowManagerBlockEntity started) {
                    show(player, started);
                }
                level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 0.8f, 1.2f);
                player.displayClientMessage(Component.translatable("holomenus.link.start"), true);
            }
            return;
        }
        if (session == null) {
            return;
        }
        if (!level.dimension().equals(session.dimension)) {
            finish(player, false);
            return;
        }
        // in linking mode every click on a block is a link / unlink, never a normal use
        cancel(event);
        if (event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        if (!(level.getBlockEntity(session.manager) instanceof WindowManagerBlockEntity be)) {
            finish(player, false);
            return;
        }
        if (onManager) {
            player.displayClientMessage(Component.translatable("holomenus.link.not_manager"), true);
            return;
        }
        if (be.isLinked(pos)) {
            be.unlink(pos);
            show(player, be);
            beam(level, session.manager, pos, RED, null);
            level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.BLOCKS, 0.8f, 0.8f);
            player.displayClientMessage(Component.translatable("holomenus.link.removed", name(level, pos),
                    be.links().size(), Config.SERVER.managerMaxLinks.get()), true);
            return;
        }
        if (!level.mayInteract(player, pos) || !player.mayBuild()
                || (level.getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.BaseContainerBlockEntity c
                    && !c.canOpen(player))) {
            player.displayClientMessage(Component.translatable("holomenus.link.no_access", name(level, pos)), true);
            return;
        }
        if (level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null) == null) {
            player.displayClientMessage(Component.translatable("holomenus.link.no_storage", name(level, pos)), true);
            return;
        }
        double range = Config.SERVER.managerLinkRange.get();
        if (Vec3.atCenterOf(pos).distanceToSqr(Vec3.atCenterOf(session.manager)) > range * range) {
            player.displayClientMessage(Component.translatable("holomenus.link.too_far", (int) range), true);
            return;
        }
        if (be.links().size() >= Config.SERVER.managerMaxLinks.get()) {
            player.displayClientMessage(Component.translatable("holomenus.link.full",
                    Config.SERVER.managerMaxLinks.get()), true);
            return;
        }
        be.link(pos);
        show(player, be);
        beam(level, session.manager, pos, GOLD, null);
        level.sendParticles(GOLD, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 14, 0.35, 0.35, 0.35, 0);
        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1f, 1.4f);
        player.displayClientMessage(Component.translatable("holomenus.link.added", name(level, pos),
                be.links().size(), Config.SERVER.managerMaxLinks.get()), true);
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        Session session = SESSIONS.get(player.getUUID());
        if (session == null || player.tickCount % 20 != 0) {
            return;
        }
        ServerLevel level = player.serverLevel();
        double range = Config.SERVER.managerOpenRange.get();
        if (!level.dimension().equals(session.dimension)
                || level.getGameTime() - session.started > TIMEOUT_TICKS
                || player.distanceToSqr(Vec3.atCenterOf(session.manager)) > range * range
                || !(level.getBlockEntity(session.manager) instanceof WindowManagerBlockEntity be)) {
            finish(player, false);
            return;
        }
        // faint beams to everything linked, only for you
        for (WindowManagerBlockEntity.Link l : be.links()) {
            beam(level, session.manager, l.pos, FAINT, player);
        }
        if (player.tickCount % 40 == 0) {
            player.displayClientMessage(Component.translatable("holomenus.link.hint",
                    be.links().size(), Config.SERVER.managerMaxLinks.get()), true);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        SESSIONS.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onServerStopped(net.neoforged.neoforge.event.server.ServerStoppedEvent event) {
        SESSIONS.clear();
    }

    /** Tells the linking player's client what to outline. */
    private static void show(ServerPlayer player, WindowManagerBlockEntity be) {
        java.util.List<BlockPos> links = new java.util.ArrayList<>();
        for (WindowManagerBlockEntity.Link l : be.links()) {
            if (links.size() < 64) {
                links.add(l.pos);
            }
        }
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player,
                new io.github.holomenus.network.LinkSessionPayload(true, be.getBlockPos(), links));
    }

    private static void finish(ServerPlayer player, boolean sound) {
        Session s = SESSIONS.remove(player.getUUID());
        if (s != null) {
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player,
                    io.github.holomenus.network.LinkSessionPayload.off());
            if (sound) {
                player.serverLevel().playSound(null, s.manager, SoundEvents.AMETHYST_BLOCK_RESONATE,
                        SoundSource.BLOCKS, 0.8f, 0.8f);
            }
            player.displayClientMessage(Component.translatable("holomenus.link.end"), true);
        }
    }

    private static void cancel(PlayerInteractEvent.RightClickBlock event) {
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    private static Component name(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).getBlock().getName();
    }

    /** A line of particles between two block centres (to everyone nearby, or only to {@code only}). */
    private static void beam(ServerLevel level, BlockPos from, BlockPos to, DustParticleOptions dust,
                             @javax.annotation.Nullable ServerPlayer only) {
        Vec3 a = Vec3.atCenterOf(from);
        Vec3 b = Vec3.atCenterOf(to);
        double len = a.distanceTo(b);
        // the faint "what is linked" beams are sparse (one point per block); the link / unlink beam is denser
        int steps = Math.max(2, Math.min(only != null ? 32 : 64, (int) (len / (only != null ? 1.0 : 0.35))));
        for (int i = 0; i <= steps; i++) {
            Vec3 p = a.lerp(b, (double) i / steps);
            if (only != null) {
                level.sendParticles(only, dust, false, p.x, p.y, p.z, 1, 0, 0, 0, 0);
            } else {
                level.sendParticles(dust, p.x, p.y, p.z, 1, 0.02, 0.02, 0.02, 0);
            }
        }
    }
}
