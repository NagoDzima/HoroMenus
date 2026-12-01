package io.github.holomenus.client;

import io.github.holomenus.network.ActiveStatePayload;
import io.github.holomenus.network.MenuSnapshot;
import io.github.holomenus.network.SlotView;
import io.github.holomenus.server.MenuTracker;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import io.github.holomenus.network.PinActionPayload;
import io.github.holomenus.network.PinViewPayload;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;

/** Your own pinned windows, as last reported by the server. Draw order = map order (last = on top). */
public final class ClientPins {
    static final LinkedHashMap<Long, PinnedWindow> PINS = new LinkedHashMap<>();

    /** Can the GUI that is open right now be pinned? */
    static boolean pinnable;
    /** Is it pinned already? */
    static boolean activePinned;
    /** Pin id of the GUI that is open right now (its pinned copy is hidden). */
    static long activePinId = ActiveStatePayload.NO_PIN;

    /** Key of the player's own inventory, shown as a read-only window / tab by the client itself. */
    static final long INVENTORY = Long.MIN_VALUE + 1;
    private static final PinnedWindow INVENTORY_WINDOW = new PinnedWindow(INVENTORY);

    private ClientPins() {}

    /** Your inventory as a window, built from what the client already knows (always up to date). */
    static PinnedWindow inventoryWindow() {
        LocalPlayer player = Minecraft.getInstance().player;
        List<SlotView> slots = new ArrayList<>();
        if (player != null) {
            for (Slot slot : player.inventoryMenu.slots) {
                slots.add(new SlotView(slot.index, slot.x, slot.y, slot.container instanceof Inventory, false, slot.getItem().copy()));
            }
        }
        INVENTORY_WINDOW.update(new MenuSnapshot(MenuTracker.INVENTORY, Component.empty(), slots, -1f, -1f));
        return INVENTORY_WINDOW;
    }

    public static void handleView(PinViewPayload payload) {
        if (!payload.open()) {
            PINS.remove(payload.pinId());
            return;
        }
        PINS.computeIfAbsent(payload.pinId(), PinnedWindow::new).update(payload.snapshot());
    }

    /** Last state from the server, and the window (container id) it belongs to. */
    private static ActiveStatePayload lastState =
            new ActiveStatePayload(false, false, ActiveStatePayload.NO_PIN, -1);
    /** True when the state above belongs to the screen that is open right now. */
    static boolean confirmed;
    /** The pin we just asked the server to open: used until the server confirms it. */
    static long expectedPin = ActiveStatePayload.NO_PIN;
    static long expectedTime;

    public static void handleActive(ActiveStatePayload payload) {
        lastState = payload;
        refresh();
    }

    /**
     * Applies the server state only if it is about the window that is open now.
     * Called every frame, so it does not matter whether the state or the screen arrived first.
     */
    static void refresh() {
        Minecraft mc = Minecraft.getInstance();
        confirmed = mc.screen instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> s
                && s.getMenu().containerId == lastState.containerId();
        pinnable = confirmed && lastState.pinnable();
        activePinned = confirmed && lastState.pinned();
        activePinId = confirmed ? lastState.pinId() : ActiveStatePayload.NO_PIN;

        boolean waiting = expectedPin != ActiveStatePayload.NO_PIN
                && System.currentTimeMillis() - expectedTime < 2000;
        if (confirmed && lastState.pinId() == expectedPin) {
            expectedPin = ActiveStatePayload.NO_PIN; // the server caught up
        } else if (!confirmed && waiting && PINS.containsKey(expectedPin)
                && !(mc.screen instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen)
                && mc.screen instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) {
            // we clicked that window ourselves, so we already know which one just opened
            pinnable = true;
            activePinned = true;
            activePinId = expectedPin;
            confirmed = true;
        }
    }

    /** Pinned windows that are drawn right now (the active one is shown by the real screen). */
    static List<PinnedWindow> visible() {
        List<PinnedWindow> out = new ArrayList<>(PINS.size());
        for (PinnedWindow w : PINS.values()) {
            if (w.id != activePinId && w.layout != null) {
                out.add(w);
            }
        }
        return out;
    }

    @Nullable
    static PinnedWindow topmostAt(double mx, double my) {
        List<PinnedWindow> list = visible();
        for (int i = list.size() - 1; i >= 0; i--) {
            if (list.get(i).contains(mx, my)) {
                return list.get(i);
            }
        }
        return null;
    }

    static void bringToFront(PinnedWindow w) {
        PINS.remove(w.id);
        PINS.put(w.id, w);
    }

    static void sendSlot(long pinId, int slot, int button, boolean shift) {
        if (Minecraft.getInstance().getConnection() != null) {
            PacketDistributor.sendToServer(new io.github.holomenus.network.PinSlotPayload(pinId, slot, button, shift));
        }
    }

    static void send(int action, long pinId) {
        if (Minecraft.getInstance().getConnection() != null) {
            PacketDistributor.sendToServer(new PinActionPayload(action, pinId));
        }
    }

    /** Tab icon: the item of the block the window belongs to. */
    static ItemStack icon(long pinId) {
        Minecraft mc = Minecraft.getInstance();
        if (pinId == INVENTORY) {
            return new ItemStack(Items.CHEST); // same icon as the survival inventory tab in creative
        }
        if (mc.level != null && pinId != ActiveStatePayload.NO_PIN) {
            Item item = mc.level.getBlockState(BlockPos.of(pinId)).getBlock().asItem();
            if (item != Items.AIR) {
                return new ItemStack(item);
            }
        }
        return new ItemStack(Items.CHEST);
    }

    static void clear() {
        lastState = new ActiveStatePayload(false, false, ActiveStatePayload.NO_PIN, -1);
        confirmed = false;
        ClientPull.clear();
        WindowLayout.clear();
        ScreenHandler.reset();
        PINS.clear();
        pinnable = false;
        activePinned = false;
        activePinId = ActiveStatePayload.NO_PIN;
    }
}
