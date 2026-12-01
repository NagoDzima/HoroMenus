package io.github.holomenus.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.holomenus.HoloMenus;
import io.github.holomenus.network.LinkSessionPayload;
import java.util.HashSet;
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
 * Linking mode outlines (like linking a Create mechanical arm): the Window Manager in amber, every linked block
 * in pulsing gold, and the block you aim at in white (a click links it) or red (a click unlinks it).
 */
@EventBusSubscriber(modid = HoloMenus.MODID, value = Dist.CLIENT)
public final class LinkHighlight {
    private static boolean active;
    private static BlockPos manager = BlockPos.ZERO;
    private static final Set<BlockPos> LINKS = new HashSet<>();

    private LinkHighlight() {}

    public static void handle(LinkSessionPayload payload) {
        active = payload.active();
        manager = payload.manager();
        LINKS.clear();
        LINKS.addAll(payload.links());
    }

    static void clear() {
        active = false;
        LINKS.clear();
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (!active || event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return;
        }
        Vec3 cam = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        float pulse = 0.65f + 0.35f * (float) Math.sin(System.currentTimeMillis() / 250.0);

        pose.pushPose();
        pose.translate(-cam.x, -cam.y, -cam.z);
        box(pose, lines, manager, 0.02, 1f, 0.62f, 0.15f, 1f);
        box(pose, lines, manager, 0.05, 1f, 0.62f, 0.15f, 0.5f);
        for (BlockPos p : LINKS) {
            box(pose, lines, p, 0.01, 1f, 0.84f, 0.3f, pulse);
        }
        HitResult hit = mc.hitResult;
        if (hit instanceof BlockHitResult bh && hit.getType() == HitResult.Type.BLOCK
                && !bh.getBlockPos().equals(manager)) {
            BlockPos at = bh.getBlockPos();
            if (LINKS.contains(at)) {
                box(pose, lines, at, 0.03, 1f, 0.35f, 0.3f, 1f); // a click unlinks it
            } else if (!mc.level.getBlockState(at).isAir()) {
                box(pose, lines, at, 0.03, 1f, 1f, 1f, 0.9f); // a click links it
            }
        }
        pose.popPose();
        buffers.endBatch(RenderType.lines());
    }

    private static void box(PoseStack pose, VertexConsumer lines, BlockPos p, double grow,
                            float r, float g, float b, float a) {
        LevelRenderer.renderLineBox(pose, lines, new AABB(p).inflate(grow), r, g, b, a);
    }
}
