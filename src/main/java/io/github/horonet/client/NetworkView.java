package io.github.horonet.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.horonet.HoroNet;
import io.github.horonet.network.NetworkViewPayload;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * The network overview (sneak + right-click a network block): the coverage squares in cyan, the router and
 * repeaters in amber, devices with an address in green and those without one in yellow; the block you aim at
 * is outlined in white.
 */
@EventBusSubscriber(modid = HoroNet.MODID, value = Dist.CLIENT)
public final class NetworkView {
    private static boolean active;
    private static final List<AABB> AREAS = new ArrayList<>();
    private static final List<BlockPos> NODES = new ArrayList<>();
    private static final Set<BlockPos> ONLINE = new HashSet<>();
    private static final Set<BlockPos> OFFLINE = new HashSet<>();

    private NetworkView() {}

    private static net.minecraft.client.multiplayer.ClientLevel level;

    public static void handle(NetworkViewPayload p) {
        active = p.active();
        level = Minecraft.getInstance().level;
        AREAS.clear();
        for (int i = 0; i + 1 < p.areaCorners().size(); i += 2) {
            BlockPos a = p.areaCorners().get(i);
            BlockPos b = p.areaCorners().get(i + 1);
            AREAS.add(new AABB(a.getX(), a.getY(), a.getZ(), b.getX() + 1, b.getY() + 1, b.getZ() + 1));
        }
        NODES.clear();
        NODES.addAll(p.nodes());
        ONLINE.clear();
        ONLINE.addAll(p.online());
        OFFLINE.clear();
        OFFLINE.addAll(p.offline());
    }

    static void clear() {
        active = false;
        AREAS.clear();
        NODES.clear();
        ONLINE.clear();
        OFFLINE.clear();
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        // after particles: fired by vanilla's renderer itself, so it also works with Sodium / Iris
        if (!active || event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return;
        }
        if (mc.level != level) { // another dimension / world: the overview belongs to the old one
            clear();
            return;
        }
        Vec3 cam = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        float pulse = 0.6f + 0.4f * (float) Math.sin(System.currentTimeMillis() / 300.0);

        pose.pushPose();
        pose.translate(-cam.x, -cam.y, -cam.z);
        for (AABB a : AREAS) {
            LevelRenderer.renderLineBox(pose, lines, a, 0.35f, 0.85f, 1f, 0.55f);
        }
        for (BlockPos p : NODES) {
            LevelRenderer.renderLineBox(pose, lines, new AABB(p).inflate(0.03), 1f, 0.62f, 0.15f, 1f);
        }
        for (BlockPos p : ONLINE) {
            LevelRenderer.renderLineBox(pose, lines, new AABB(p).inflate(0.01), 0.35f, 1f, 0.45f, pulse);
        }
        for (BlockPos p : OFFLINE) {
            LevelRenderer.renderLineBox(pose, lines, new AABB(p).inflate(0.01), 1f, 0.9f, 0.25f, pulse);
        }
        HitResult hit = mc.hitResult;
        if (hit instanceof BlockHitResult bh && hit.getType() == HitResult.Type.BLOCK
                && !mc.level.getBlockState(bh.getBlockPos()).isAir()) {
            LevelRenderer.renderLineBox(pose, lines, new AABB(bh.getBlockPos()).inflate(0.04), 1f, 1f, 1f, 0.9f);
        }
        pose.popPose();
        buffers.endBatch(RenderType.lines());
    }
}
