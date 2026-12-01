package io.github.holomenus.client;

import io.github.holomenus.network.MenuSnapshot;
import io.github.holomenus.network.SlotView;
import javax.annotation.Nullable;

/** One of your own pinned windows, drawn next to the GUI you have open. */
final class PinnedWindow {
    final long id;
    MenuSnapshot snapshot = MenuSnapshot.EMPTY;
    @Nullable Layout layout;
    boolean placed;
    int x;
    int y;

    PinnedWindow(long id) {
        this.id = id;
    }

    void update(MenuSnapshot snapshot) {
        this.snapshot = snapshot;
        this.layout = Layout.of(snapshot);
    }

    int width() {
        return layout != null ? layout.width : 176;
    }

    int height() {
        return layout != null ? layout.height : 166;
    }

    boolean contains(double mx, double my) {
        return mx >= x && my >= y && mx < x + width() && my < y + height();
    }

    boolean inTitleBar(double my) {
        return my < y + 14;
    }

    boolean inCloseButton(double mx, double my) {
        int cx = x + width() - 12;
        int cy = y + 3;
        return mx >= cx && my >= cy && mx < cx + 9 && my < cy + 9;
    }

    @Nullable
    SlotView slotAt(double mx, double my) {
        double lx = mx - x;
        double ly = my - y;
        for (SlotView s : snapshot.slots()) {
            if (lx >= s.x() - 1 && ly >= s.y() - 1 && lx < s.x() + 17 && ly < s.y() + 17) {
                return s;
            }
        }
        return null;
    }
}
