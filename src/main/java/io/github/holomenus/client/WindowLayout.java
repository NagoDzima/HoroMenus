package io.github.holomenus.client;

import io.github.holomenus.Config;
import io.github.holomenus.network.ActiveStatePayload;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;

/**
 * Where every window of your own screen goes. Deliberately simple:
 * <ul>
 *   <li>the MAIN window in the middle, with the pinned windows as creative-style tabs on top of it;</li>
 *   <li>a LEFT and a RIGHT dock next to it: each a column of pinned windows stacked top to bottom.</li>
 * </ul>
 * You choose a dock by dragging: left of the main window = left dock, right of it = right dock, onto it =
 * back to the tabs. The whole group is centred on screen. If something does not fit right now (smaller
 * screen, bigger window), it is shown as a tab for this frame only: your choice is never thrown away.
 */
final class WindowLayout {
    /** Key of the main window (the pinned windows use their pin id, i.e. a block position). */
    static final long MAIN = Long.MAX_VALUE;
    static final int GAP = 4;
    static final int TAB_SPACE = 22;
    static final int TAB_W = 24;
    static final int TAB_H = 20;
    static final int TAB_STEP = 26;

    enum Side { LEFT, RIGHT }

    /** Your docks, top to bottom. A pin is in at most one of them. */
    static final List<Long> LEFT = new ArrayList<>();
    static final List<Long> RIGHT = new ArrayList<>();

    /** What the main cell showed last time it held the open window (a pin id, INVENTORY, or NO_PIN). */
    static long lastMain = ActiveStatePayload.NO_PIN;

    /**
     * Where a dragged window would go: a dock and the window it goes in front of ({@code before} == null: at the
     * bottom), or back to the tabs (side == null).
     */
    record Target(@Nullable Side side, @Nullable Long before) {
        static final Target TABS = new Target(null, null);
    }

    private static void insert(List<Long> list, long pinId, @Nullable Long before) {
        int i = before == null ? -1 : list.indexOf(before);
        list.add(i < 0 ? list.size() : i, pinId);
    }

    record Tab(long pinId, boolean selected, int x, int y) {}

    /** Everything computed for one frame of one screen. */
    static final class Frame {
        Screen screen;
        /** key -> {x, y, w, h}: MAIN and every docked window that is shown. */
        Map<Long, int[]> rects = new HashMap<>();
        /** Key whose rect the real (active) screen occupies. */
        long activeKey = MAIN;
        /** Pinned window shown read-only in the MAIN cell when the active one is docked elsewhere. */
        @Nullable PinnedWindow mainStatic;
        List<Tab> tabs = new ArrayList<>();
        boolean managed;
        /** The docks as shown this frame (only what fits). */
        List<Long> left = List.of();
        List<Long> right = List.of();
        /** {x, y, w, h} of the main window. */
        int[] mainRect = new int[4];
    }

    private WindowLayout() {}

    // ------------------------------------------------------------------ state

    static boolean isDocked(long id) {
        return LEFT.contains(id) || RIGHT.contains(id);
    }

    /** Puts the pin where the target says (a dock position, or back to the tabs). */
    static void apply(long pinId, Target target) {
        LEFT.remove(pinId);
        RIGHT.remove(pinId);
        if (target.side() != null) {
            insert(target.side() == Side.LEFT ? LEFT : RIGHT, pinId, target.before());
        }
    }

    static void clear() {
        lastMain = ActiveStatePayload.NO_PIN;
        LEFT.clear();
        RIGHT.clear();
    }

    // ------------------------------------------------------------------ build

    /** The layout as it is. */
    static Frame build(Screen screen, int activeW, int activeH, @Nullable int[] fixedMain) {
        return build(screen, activeW, activeH, 0L, null, true, fixedMain);
    }

    /** The layout if {@code pinId} were moved to {@code target} (live preview while dragging); nothing changes. */
    static Frame preview(Screen screen, int activeW, int activeH, long pinId, Target target,
                         @Nullable int[] fixedMain) {
        return build(screen, activeW, activeH, pinId, target, false, fixedMain);
    }

    /**
     * @param fixedMain where the open window must stay ({x, y}), for screens we cannot move (owo-lib: their
     *                  panel is laid out by the library, only the slots would follow). The docks are then placed
     *                  around it, and the open window itself is never shown in a dock. null: free layout.
     */
    private static Frame build(Screen screen, int activeW, int activeH, long movePin, @Nullable Target move,
                               boolean commit, @Nullable int[] fixedMain) {
        Map<Long, PinnedWindow> pins = ClientPins.PINS;
        LEFT.removeIf(id -> !pins.containsKey(id));
        RIGHT.removeIf(id -> !pins.containsKey(id));

        Frame f = new Frame();
        f.screen = screen;
        f.managed = !pins.isEmpty();

        // the docks we want to show this frame (a copy: the user's choice is never changed here)
        List<Long> left = new ArrayList<>(LEFT);
        List<Long> right = new ArrayList<>(RIGHT);
        if (move != null) {
            left.remove(movePin);
            right.remove(movePin);
            if (move.side() != null) {
                insert(move.side() == Side.LEFT ? left : right, movePin, move.before());
            }
        }
        // only windows we can actually draw
        left.removeIf(id -> !drawable(id));
        right.removeIf(id -> !drawable(id));

        boolean activeIsInventory = screen instanceof InventoryScreen;
        // the inventory never belongs to a pin, even if the server has not told us yet that the old one closed
        long activePin = activeIsInventory ? ActiveStatePayload.NO_PIN : ClientPins.activePinId;
        if (fixedMain != null) { // an unmovable open window always stays the main one
            left.remove(activePin);
            right.remove(activePin);
        }

        // What does not fit is shown as a tab this frame. A window being dragged in is the first to go
        // (so the preview says "no room" instead of pushing another window out); then the last window of
        // the taller column.
        if (move != null && move.side() != null && !fits(screen, left, right, activePin, activeW, activeH, fixedMain)) {
            left.remove(movePin);
            right.remove(movePin);
        }
        for (int guard = 0; guard < 64 && !fits(screen, left, right, activePin, activeW, activeH, fixedMain); guard++) {
            boolean fromRight;
            if (fixedMain != null) { // around a fixed window each side must fit on its own
                fromRight = !right.isEmpty() && !sideFits(screen, right, false, activePin, activeW, activeH, fixedMain);
                if (!fromRight && left.isEmpty()) {
                    fromRight = true;
                }
            } else {
                fromRight = !right.isEmpty()
                        && (left.isEmpty() || height(right, activePin, activeW, activeH)
                                >= height(left, activePin, activeW, activeH));
            }
            if ((fromRight ? right : left).isEmpty()) {
                break;
            }
            List<Long> from = fromRight ? right : left;
            from.remove(from.size() - 1);
        }
        f.left = left;
        f.right = right;
        boolean activeDocked = activePin != ActiveStatePayload.NO_PIN
                && (left.contains(activePin) || right.contains(activePin));

        // 1) what the main cell shows, and which tab is selected
        long selected;
        int mainW;
        int mainH;
        if (!activeDocked) {
            f.activeKey = MAIN;
            mainW = activeW;
            mainH = activeH;
            if (activeIsInventory) {
                if (commit) {
                    lastMain = ClientPins.INVENTORY;
                }
                selected = ClientPins.INVENTORY;
            } else {
                if (commit && ClientPins.confirmed) { // not while we still wait to hear which window this is
                    lastMain = pins.containsKey(activePin) ? activePin : ActiveStatePayload.NO_PIN;
                }
                selected = ClientPins.pinnable ? activePin : ActiveStatePayload.NO_PIN;
            }
        } else {
            // the open window is docked: the main cell keeps showing what it showed before
            f.activeKey = activePin;
            PinnedWindow main = mainStatic(left, right, activePin);
            f.mainStatic = main;
            selected = main.id;
            mainW = main.width();
            mainH = main.height();
        }

        // 2) tabs in a stable order: inventory, then pins in the order they were pinned (those not docked),
        //    then (at the end) the open block if it is not pinned yet
        f.tabs.add(new Tab(ClientPins.INVENTORY, selected == ClientPins.INVENTORY, 0, 0));
        for (PinnedWindow w : pins.values()) {
            if (!left.contains(w.id) && !right.contains(w.id) && w.layout != null) {
                f.tabs.add(new Tab(w.id, w.id == selected, 0, 0));
            }
        }
        if (selected != ActiveStatePayload.NO_PIN && selected != ClientPins.INVENTORY && !pins.containsKey(selected)) {
            f.tabs.add(new Tab(selected, true, 0, 0));
        }
        if (pins.isEmpty()) {
            f.tabs.clear(); // nothing pinned: plain vanilla look
        }

        // 3) geometry: [left column] gap [main] gap [right column], centred as a group
        int lw = width(left, activePin, activeW);
        int rw = width(right, activePin, activeW);
        int total = mainW + (lw > 0 ? lw + GAP : 0) + (rw > 0 ? rw + GAP : 0);
        int x0 = (screen.width - total) / 2;
        int top = f.tabs.isEmpty() ? 2 : TAB_SPACE;
        int mainX = fixedMain != null ? fixedMain[0] : x0 + (lw > 0 ? lw + GAP : 0);
        int mainY = fixedMain != null ? fixedMain[1] : Math.max(top, (screen.height - mainH) / 2);
        f.mainRect = new int[] {mainX, mainY, mainW, mainH};
        f.rects.put(MAIN, f.mainRect);
        int centreY = mainY + mainH / 2;
        placeColumn(f, left, activePin, activeW, activeH, mainX - GAP, true, centreY, screen.height);
        placeColumn(f, right, activePin, activeW, activeH, mainX + mainW + GAP, false, centreY, screen.height);
        placeTabs(f);
        return f;
    }

    /** What the main cell shows while the open window is docked: the window it showed before, or your inventory. */
    private static PinnedWindow mainStatic(List<Long> left, List<Long> right, long activePin) {
        PinnedWindow remembered = ClientPins.PINS.get(lastMain);
        if (lastMain != ClientPins.INVENTORY && remembered != null && remembered.layout != null
                && !left.contains(lastMain) && !right.contains(lastMain) && lastMain != activePin) {
            return remembered;
        }
        return ClientPins.inventoryWindow(); // nothing better: your inventory, never an empty hole
    }

    private static boolean drawable(long id) {
        if (id == ClientPins.activePinId) {
            return true;
        }
        PinnedWindow w = ClientPins.PINS.get(id);
        return w != null && w.layout != null;
    }

    /** Stacks a column next to the main window, centred on its middle; windows hug the main window's side. */
    private static void placeColumn(Frame f, List<Long> ids, long activePin, int activeW, int activeH, int edgeX,
                                    boolean leftSide, int centreY, int screenH) {
        if (ids.isEmpty()) {
            return;
        }
        int h = height(ids, activePin, activeW, activeH);
        int y = Math.max(2, Math.min(centreY - h / 2, screenH - h - 2));
        for (long id : ids) {
            int[] size = size(id, activePin, activeW, activeH);
            int x = leftSide ? edgeX - size[0] : edgeX;
            f.rects.put(id, new int[] {x, y, size[0], size[1]});
            y += size[1] + GAP;
        }
    }

    private static void placeTabs(Frame f) {
        int[] main = f.mainRect;
        List<Tab> placed = new ArrayList<>();
        // the row may run past the window edge (like the creative inventory), up to the screen edge
        int max = Math.max(1, (f.screen.width - main[0] - 4) / TAB_STEP);
        List<Tab> shown = new ArrayList<>(f.tabs.subList(0, Math.min(max, f.tabs.size())));
        if (shown.size() < f.tabs.size()) {
            for (Tab t : f.tabs) { // never hide the selected tab
                if (t.selected() && !shown.contains(t)) {
                    shown.set(shown.size() - 1, t);
                }
            }
        }
        for (int i = 0; i < shown.size(); i++) {
            Tab t = shown.get(i);
            placed.add(new Tab(t.pinId(), t.selected(), main[0] + 4 + i * TAB_STEP, main[1] - TAB_H));
        }
        f.tabs = placed;
    }

    // ------------------------------------------------------------------ sizes

    private static int[] size(long id, long activePin, int activeW, int activeH) {
        if (id == activePin) {
            return new int[] {activeW, activeH};
        }
        PinnedWindow w = ClientPins.PINS.get(id);
        return w != null ? new int[] {w.width(), w.height()} : new int[] {176, 166};
    }

    private static int width(List<Long> ids, long activePin, int activeW) {
        int w = 0;
        for (long id : ids) {
            w = Math.max(w, size(id, activePin, activeW, 0)[0]);
        }
        return w;
    }

    private static int height(List<Long> ids, long activePin, int activeW, int activeH) {
        int h = 0;
        for (long id : ids) {
            h += size(id, activePin, activeW, activeH)[1];
        }
        return ids.isEmpty() ? 0 : h + GAP * (ids.size() - 1);
    }

    /** Around a fixed open window: does this column fit between it and the screen edge (keeping JEI / EMI room)? */
    private static boolean sideFits(Screen screen, List<Long> ids, boolean leftSide, long activePin,
                                    int activeW, int activeH, int[] fixedMain) {
        if (ids.isEmpty()) {
            return true;
        }
        int reserve = Config.CLIENT.reservedSideSpace.get();
        int w = width(ids, activePin, activeW);
        boolean wide = leftSide
                ? fixedMain[0] - GAP - w >= reserve
                : fixedMain[0] + activeW + GAP + w <= screen.width - reserve;
        return wide && height(ids, activePin, activeW, activeH) <= screen.height - 4;
    }

    /** Does it all fit, leaving reservedSideSpace on both sides for JEI / EMI when anything is docked? */
    private static boolean fits(Screen screen, List<Long> left, List<Long> right, long activePin,
                                int activeW, int activeH, @Nullable int[] fixedMain) {
        if (left.isEmpty() && right.isEmpty()) {
            return true;
        }
        if (fixedMain != null) {
            return sideFits(screen, left, true, activePin, activeW, activeH, fixedMain)
                    && sideFits(screen, right, false, activePin, activeW, activeH, fixedMain);
        }
        boolean activeDocked = activePin != ActiveStatePayload.NO_PIN
                && (left.contains(activePin) || right.contains(activePin));
        int mainW = activeDocked ? mainStatic(left, right, activePin).width() : activeW;
        int lw = width(left, activePin, activeW);
        int rw = width(right, activePin, activeW);
        int total = mainW + (lw > 0 ? lw + GAP : 0) + (rw > 0 ? rw + GAP : 0);
        int reserve = Config.CLIENT.reservedSideSpace.get();
        if (total > screen.width - 2 * reserve) {
            return false;
        }
        int maxH = screen.height - 4;
        return height(left, activePin, activeW, activeH) <= maxH && height(right, activePin, activeW, activeH) <= maxH;
    }

    // ------------------------------------------------------------------ drag targets

    /**
     * Where a window dragged to (mx, my) would go: left of the main window = left dock, right of it = right
     * dock, on it (or on its tabs) = back to the tabs. In a dock, the position follows the cursor height.
     */
    static Target targetAt(Frame base, long pinId, double mx, double my) {
        int[] m = base.mainRect;
        if (mx >= m[0] && mx < m[0] + m[2]) {
            return Target.TABS;
        }
        // the tab row may run past the window's right edge: that is still "the tabs"
        if (mx >= m[0] && my >= m[1] - TAB_SPACE && my < m[1] && !base.tabs.isEmpty()) {
            Tab last = base.tabs.get(base.tabs.size() - 1);
            if (mx < last.x() + TAB_W) {
                return Target.TABS;
            }
        }
        Side side = mx < m[0] ? Side.LEFT : Side.RIGHT;
        List<Long> column = side == Side.LEFT ? base.left : base.right;
        for (long id : column) {
            if (id == pinId) {
                continue;
            }
            int[] r = base.rects.get(id);
            if (r != null && my < r[1] + r[3] / 2.0) {
                return new Target(side, id); // goes in front of the first window whose middle is below the cursor
            }
        }
        return new Target(side, null);
    }

    /** Did the preview really put the pin where the target says (false = no room there)? */
    static boolean landed(Frame preview, long pinId, Target target) {
        if (target.side() == null) {
            return true;
        }
        return (target.side() == Side.LEFT ? preview.left : preview.right).contains(pinId);
    }
}
