package io.github.holomenus.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.holomenus.Config;
import io.github.holomenus.HoloMenus;
import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;

/**
 * Draws another player's windows in the world: the open one in front of them, the pinned ones
 * continuing left and right along the same arc. More windows make the arc longer, and once it would
 * wrap further than {@code maxArcDegrees} the radius grows instead, so it never closes around the player.
 * Front faces are see-through (opacity from the config); from behind you only see a faint grey plate.
 */
@EventBusSubscriber(modid = HoloMenus.MODID, value = Dist.CLIENT)
public final class HoloRenderer {
    private static final int SEGMENTS_PER_SHEET = 10;
    private static final int GAP_PIXELS = 8;

    private HoloRenderer() {}

    @SubscribeEvent
    public static void onRenderPlayer(RenderPlayerEvent.Post event) {
        if (!Config.CLIENT.enabled.get()) {
            return;
        }
        Player player = event.getEntity();
        Panel panel = ClientPanels.get(player.getId());
        if (panel == null || panel.sheets.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && player.isInvisibleTo(mc.player)) {
            return;
        }
        double maxDistance = Config.CLIENT.maxDistance.get();
        Vec3 camera = mc.gameRenderer.getMainCamera().getPosition();
        if (player.position().distanceToSqr(camera) > maxDistance * maxDistance) {
            return;
        }
        float partialTick = event.getPartialTick();
        float a = panel.anim(partialTick);
        if (a <= 0.001f) {
            return;
        }
        float ease = 1f - (1f - a) * (1f - a) * (1f - a);

        // display order (viewer's left -> right): ... 4 2 0 1 3 ...  (0 = the open window, in the middle)
        Deque<Sheet> order = new ArrayDeque<>();
        int n = 0;
        for (Sheet s : panel.sheets) {
            if (!s.ready()) {
                continue;
            }
            if (n == 0) {
                order.add(s);
            } else if (n % 2 == 1) {
                order.addLast(s);
            } else {
                order.addFirst(s);
            }
            n++;
        }
        if (order.isEmpty()) {
            return;
        }

        float px = Config.CLIENT.blocksPerPixel.get().floatValue();
        float gap = GAP_PIXELS * px;
        float total = gap * (order.size() - 1);
        for (Sheet s : order) {
            total += s.layout.width * px;
        }
        float maxArc = (float) Math.toRadians(Config.CLIENT.maxArcDegrees.get());
        float radius = Math.max(Config.CLIENT.radius.get().floatValue(), total / maxArc);

        // body yaw -> forward / right vectors (yaw 0 looks towards +Z); positive angle = player's right
        float yaw = Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot) * Mth.DEG_TO_RAD;
        float fx = -Mth.sin(yaw);
        float fz = Mth.cos(yaw);
        float rx = -Mth.cos(yaw);
        float rz = -Mth.sin(yaw);

        float centerY = player.getBbHeight() * Config.CLIENT.heightFactor.get().floatValue();
        float alpha = Config.CLIENT.opacity.get().floatValue() * ease;
        PoseStack.Pose pose = event.getPoseStack().last();
        MultiBufferSource buffers = event.getMultiBufferSource();

        // The viewer stands in front of the player, so the viewer's left is the player's right
        // (largest angle). Walk from there towards the other end.
        float cursor = total / (2f * radius);
        for (Sheet s : order) {
            Layout l = s.layout;
            float arcW = l.width * px / radius;
            float aLeft = cursor;
            float aRight = cursor - arcW;
            cursor = aRight - gap / radius;

            float h = l.height * px * ease;
            float y0 = centerY - h / 2f;
            float y1 = centerY + h / 2f;

            // back side: a faint grey plate, only visible from behind (faces inwards)
            float bu = 4f / l.width;
            float bv = 1f - 4f / l.height;
            VertexConsumer back = buffers.getBuffer(RenderType.entityTranslucentCull(s.textureId));
            for (int i = 0; i < SEGMENTS_PER_SHEET; i++) {
                float a0 = Mth.lerp((float) i / SEGMENTS_PER_SHEET, aLeft, aRight);
                float a1 = Mth.lerp((float) (i + 1) / SEGMENTS_PER_SHEET, aLeft, aRight);
                strip(back, pose, fx, fz, rx, rz, radius - 0.01f, a1, a0, y0, y1,
                        bu, bu, bv, bv, 0.35f, alpha * 0.7f, event.getPackedLight(), -1f);
            }

            // the window itself, full-bright like a hologram, only visible from the front
            VertexConsumer front = buffers.getBuffer(RenderType.entityTranslucentCull(s.textureId));
            for (int i = 0; i < SEGMENTS_PER_SHEET; i++) {
                float t0 = (float) i / SEGMENTS_PER_SHEET;
                float t1 = (float) (i + 1) / SEGMENTS_PER_SHEET;
                float a0 = Mth.lerp(t0, aLeft, aRight);
                float a1 = Mth.lerp(t1, aLeft, aRight);
                // framebuffer textures are stored bottom-up: v = 1 is the top of the GUI
                strip(front, pose, fx, fz, rx, rz, radius, a0, a1, y0, y1,
                        t0, t1, 0f, 1f, 1f, alpha, LightTexture.FULL_BRIGHT, 1f);
            }
        }
    }

    /**
     * One vertical strip between angles aFirst and aSecond, wound counter-clockwise as seen from the side
     * the normal points to (outwards for normalSign = 1). (uFirst at aFirst, uSecond at aSecond)
     */
    private static void strip(VertexConsumer vc, PoseStack.Pose pose, float fx, float fz, float rx, float rz,
                              float r, float aFirst, float aSecond, float y0, float y1,
                              float uFirst, float uSecond, float vBottom, float vTop,
                              float shade, float alpha, int light, float normalSign) {
        float c0 = Mth.cos(aFirst);
        float s0 = Mth.sin(aFirst);
        float c1 = Mth.cos(aSecond);
        float s1 = Mth.sin(aSecond);
        float n0x = fx * c0 + rx * s0;
        float n0z = fz * c0 + rz * s0;
        float n1x = fx * c1 + rx * s1;
        float n1z = fz * c1 + rz * s1;

        vertex(vc, pose, n0x * r, y0, n0z * r, uFirst, vBottom, shade, alpha, light, normalSign * n0x, normalSign * n0z);
        vertex(vc, pose, n1x * r, y0, n1z * r, uSecond, vBottom, shade, alpha, light, normalSign * n1x, normalSign * n1z);
        vertex(vc, pose, n1x * r, y1, n1z * r, uSecond, vTop, shade, alpha, light, normalSign * n1x, normalSign * n1z);
        vertex(vc, pose, n0x * r, y1, n0z * r, uFirst, vTop, shade, alpha, light, normalSign * n0x, normalSign * n0z);
    }

    private static void vertex(VertexConsumer vc, PoseStack.Pose pose, float x, float y, float z,
                               float u, float v, float shade, float alpha, int light, float nx, float nz) {
        vc.addVertex(pose, x, y, z)
                .setColor(shade, shade, shade, alpha)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(pose, nx, 0f, nz);
    }
}
