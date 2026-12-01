package io.github.holomenus.client;

import io.github.holomenus.network.MenuViewPayload;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;

/** All panels of other players that this client currently knows about. */
public final class ClientPanels {
    private static final Map<Integer, Panel> PANELS = new HashMap<>();

    private ClientPanels() {}

    /** Network handler (runs on the client main thread). */
    public static void handle(MenuViewPayload payload) {
        Panel panel = PANELS.get(payload.entityId());
        if (!payload.open()) {
            if (panel != null) {
                panel.closing = true;
            }
            return;
        }
        if (panel == null) {
            panel = new Panel(payload.entityId());
            PANELS.put(payload.entityId(), panel);
        }
        panel.update(payload.snapshots());
    }

    @Nullable
    static Panel get(int entityId) {
        return PANELS.get(entityId);
    }

    static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            clear();
            return;
        }
        Iterator<Panel> it = PANELS.values().iterator();
        while (it.hasNext()) {
            Panel panel = it.next();
            panel.tick();
            boolean entityPresent = mc.level.getEntity(panel.entityId) != null;
            panel.missingTicks = entityPresent ? 0 : panel.missingTicks + 1;
            if ((panel.closing && panel.anim <= 0f) || panel.missingTicks > 40) {
                panel.release();
                it.remove();
            }
        }
    }

    /** Re-paints panels whose contents changed. Called once per frame, before the world renders. */
    static void paintDirty() {
        if (Minecraft.getInstance().level == null) {
            return;
        }
        for (Panel panel : PANELS.values()) {
            for (Sheet sheet : panel.sheets) {
                if (sheet.dirty) {
                    PanelPainter.paint(sheet);
                }
            }
        }
    }

    static void clear() {
        for (Panel panel : PANELS.values()) {
            panel.release();
        }
        PANELS.clear();
    }
}
