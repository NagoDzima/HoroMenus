package io.github.holomenus.client;

import io.github.holomenus.network.MenuSnapshot;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.Mth;

/**
 * Client-side hologram of one other player: the window they have open (sheet 0)
 * plus their pinned windows (sheets 1..n), drawn side by side along an arc.
 */
final class Panel {
    final int entityId;
    final List<Sheet> sheets = new ArrayList<>();

    boolean closing;
    int missingTicks;
    float anim;
    float prevAnim;

    Panel(int entityId) {
        this.entityId = entityId;
    }

    void update(List<MenuSnapshot> snapshots) {
        while (sheets.size() > snapshots.size()) {
            sheets.remove(sheets.size() - 1).release();
        }
        for (int i = 0; i < snapshots.size(); i++) {
            if (i >= sheets.size()) {
                sheets.add(new Sheet(entityId, i));
            }
            sheets.get(i).update(snapshots.get(i));
        }
        closing = false;
    }

    void tick() {
        prevAnim = anim;
        anim = closing ? Math.max(0f, anim - 0.25f) : Math.min(1f, anim + 0.2f);
    }

    float anim(float partialTick) {
        return Mth.lerp(partialTick, prevAnim, anim);
    }

    void release() {
        for (Sheet s : sheets) {
            s.release();
        }
        sheets.clear();
    }
}
