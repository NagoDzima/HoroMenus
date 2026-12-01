package io.github.holomenus.client;

import io.github.holomenus.network.BoundManagerPayload;
import io.github.holomenus.network.OpenBoundPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/** The Window Manager you use as your inventory, as the server told us. */
public final class ClientBinding {
    private static boolean bound;
    private static BlockPos pos = BlockPos.ZERO;
    private static ResourceLocation dimension = ResourceLocation.withDefaultNamespace("overworld");
    private static double range;
    private static long lastRequest;
    /** The server could not open it: let the next inventory screen through untouched. */
    private static boolean bypassOnce;

    private ClientBinding() {}

    public static void handle(BoundManagerPayload payload) {
        bound = payload.bound();
        pos = payload.pos();
        dimension = payload.dimension();
        range = payload.range();
    }

    static boolean isBound(BlockPos manager) {
        return bound && pos.equals(manager);
    }

    /** Should E open the manager instead of the inventory right now? */
    static boolean shouldOpenManager() {
        Minecraft mc = Minecraft.getInstance();
        if (bypassOnce) {
            bypassOnce = false;
            return false;
        }
        if (!bound || mc.player == null || mc.screen != null || Screen.hasShiftDown() || mc.getConnection() == null
                || mc.player.isSpectator() || (mc.gameMode != null && mc.gameMode.hasInfiniteItems())) {
            return false; // creative keeps its own inventory
        }
        if (!mc.player.level().dimension().location().equals(dimension)) {
            return false;
        }
        double r = range - 0.5; // a little margin, the server checks again (and closes only 2 blocks later)
        return mc.player.distanceToSqr(Vec3.atCenterOf(pos)) <= r * r;
    }

    static void openManager() {
        long now = System.currentTimeMillis();
        if (now - lastRequest < 500) {
            return; // E pressed again before the answer came: do not open it twice
        }
        lastRequest = now;
        PacketDistributor.sendToServer(OpenBoundPayload.INSTANCE);
    }

    /** The server said no (too far, gone...): open the normal inventory instead, so E never does nothing. */
    public static void refused() {
        Minecraft mc = Minecraft.getInstance();
        lastRequest = 0;
        if (mc.player != null && mc.screen == null) {
            bypassOnce = true;
            mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
        }
    }

    static void clear() {
        bound = false;
    }
}
