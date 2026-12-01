package io.github.holomenus.client;

import io.github.holomenus.Config;
import io.github.holomenus.network.ActiveStatePayload;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;

/**
 * Grid layout of all visible windows, like window snapping in Windows.
 *
 * <p>Cell (0,0) is the MAIN cell: it holds the window you have open, with the other pinned windows
 * as creative-style tabs on top of it. A pinned window can be dragged out of the tabs into a free
 * cell next to any visible window ("docked"). The whole group is centred on screen; a cell is only
 * offered if the group still fits, leaving {@code reservedSideSpace} on both sides for JEI / EMI
 * when there is more than one column. That is what limits how many windows fit at a given GUI scale.
 */
final class WindowLayout {
    /** Key of the main cell (the pinned windows use their pin id, i.e. a block position). */
    static final long MAIN = Long.MAX_VALUE;
    static final int GAP = 4;
    static final int TAB_SPACE = 22;
    static final int TAB_W = 24;
    static final int TAB_H = 20;
    static final int TAB_STEP = 26;

    /** What the main cell showed last time it held the open window (a pin id, INVENTORY, or NO_PIN). */
    static long lastMain = ActiveStatePayload.NO_PIN;

    /** Docked windows: pin id -> {col, row}. Never (0,0). */
    static final Map<Long, int[]> CELLS = new LinkedHashMap<>();

    record Item(long key, int w, int h, int col, int row) {}

    record Tab(long pinId, boolean selected, int x, int y) {}

    /** Everything computed for one frame of one screen. */
    static final class Frame {
        Screen screen;
        List<Item> items = new ArrayList<>();
        Map<Long, int[]> rects = new HashMap<>();
        /** Key whose rect the real (active) screen occupies. */
        long activeKey = MAIN;
        /** Pinned window shown read-only in the MAIN cell when the active one is docked elsewhere. */
        @Nullable PinnedWindow mainStatic;
        List<Tab> tabs = new ArrayList<>();
        boolean managed;
    }

    private WindowLayout() {}

    // ------------------------------------------------------------------ build

    static Frame build(Screen screen, int activeW, int activeH) {
        Frame f = new Frame();
        f.screen = screen;
        Map<Long, PinnedWindow> pins = ClientPins.PINS;
        f.managed = !pins.isEmpty();
        CELLS.keySet().removeIf(id -> !pins.containsKey(id));

        for (int attempt = 0; attempt < 32; attempt++) {
            fill(f, activeW, activeH);
            if (fits(f.items, screen.width, screen.height, !f.tabs.isEmpty()) || CELLS.isEmpty()) {
                break;
            }
            // screen got smaller (resize / GUI scale): send the last docked window back to the tabs
            Long last = null;
            for (Long id : CELLS.keySet()) {
                last = id;
            }
            CELLS.remove(last);
        }
        f.rects = compute(f.items, screen.width, screen.height, !f.tabs.isEmpty());
        placeTabs(f);
        return f;
    }

    private static void placeTabs(Frame f) {
        int[] main = f.rects.get(MAIN);
        if (main == null) {
            f.tabs = new ArrayList<>();
            return;
        }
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

    /**
     * What the screen would look like if {@code pinId} were docked at (col,row), or undocked when col is null.
     * Returns null if that does not fit. Nothing is changed.
     */
    @Nullable
    static Frame simulate(Frame current, long pinId, @Nullable int[] cell, int activeW, int activeH) {
        Map<Long, int[]> backup = new LinkedHashMap<>();
        for (Map.Entry<Long, int[]> e : CELLS.entrySet()) {
            backup.put(e.getKey(), e.getValue().clone());
        }
        long backupMain = lastMain;
        try {
            CELLS.remove(pinId);
            if (cell != null) {
                CELLS.put(pinId, cell.clone());
            }
            Frame f = new Frame();
            f.screen = current.screen;
            f.managed = true;
            fill(f, activeW, activeH);
            if (!fits(f.items, f.screen.width, f.screen.height, !f.tabs.isEmpty())) {
                return null;
            }
            f.rects = compute(f.items, f.screen.width, f.screen.height, !f.tabs.isEmpty());
            placeTabs(f);
            return f;
        } finally {
            CELLS.clear();
            CELLS.putAll(backup);
            lastMain = backupMain;
        }
    }

    private static void fill(Frame f, int activeW, int activeH) {
        f.items = new ArrayList<>();
        f.tabs = new ArrayList<>();
        f.mainStatic = null;
        Map<Long, PinnedWindow> pins = ClientPins.PINS;
        boolean activeIsInventory = f.screen instanceof InventoryScreen;
        // the inventory never belongs to a pin, even if the server has not told us yet that the old one closed
        long activePin = activeIsInventory ? ActiveStatePayload.NO_PIN : ClientPins.activePinId;
        boolean activeDocked = activePin != ActiveStatePayload.NO_PIN && CELLS.containsKey(activePin);

        // 1) what the main cell shows, and which tab is selected
        long selected;
        if (!activeDocked) {
            f.activeKey = MAIN;
            f.items.add(new Item(MAIN, activeW, activeH, 0, 0));
            if (activeIsInventory) {
                lastMain = ClientPins.INVENTORY;
                selected = ClientPins.INVENTORY;
            } else {
                if (ClientPins.confirmed) { // not while we still wait to hear which window this is
                    lastMain = pins.containsKey(activePin) ? activePin : ActiveStatePayload.NO_PIN;
                }
                selected = ClientPins.pinnable ? activePin : ActiveStatePayload.NO_PIN;
            }
        } else {
            // the open window is docked elsewhere: the main cell keeps showing what it showed before
            f.activeKey = activePin;
            PinnedWindow main = null;
            PinnedWindow remembered = pins.get(lastMain);
            if (lastMain != ClientPins.INVENTORY && remembered != null && remembered.layout != null
                    && !CELLS.containsKey(lastMain) && lastMain != activePin) {
                main = remembered;
            }
            if (main == null) {
                main = ClientPins.inventoryWindow(); // nothing better: your inventory, never an empty hole
            }
            f.mainStatic = main;
            selected = main.id;
            f.items.add(new Item(MAIN, main.width(), main.height(), 0, 0));
        }

        // 2) tabs in a stable order: inventory, then pins in the order they were pinned,
        //    then (at the end) the open block if it is not pinned yet
        f.tabs.add(new Tab(ClientPins.INVENTORY, selected == ClientPins.INVENTORY, 0, 0));
        for (PinnedWindow w : pins.values()) {
            if (!CELLS.containsKey(w.id) && w.layout != null) {
                f.tabs.add(new Tab(w.id, w.id == selected, 0, 0));
            }
        }
        if (selected != ActiveStatePayload.NO_PIN && selected != ClientPins.INVENTORY && !pins.containsKey(selected)) {
            f.tabs.add(new Tab(selected, true, 0, 0));
        }

        // 3) docked windows
        for (Map.Entry<Long, int[]> e : CELLS.entrySet()) {
            long id = e.getKey();
            int[] cell = e.getValue();
            if (id == activePin) {
                f.items.add(new Item(id, activeW, activeH, cell[0], cell[1]));
            } else {
                PinnedWindow w = pins.get(id);
                if (w != null && w.layout != null) {
                    f.items.add(new Item(id, w.width(), w.height(), cell[0], cell[1]));
                }
            }
        }
        if (pins.isEmpty()) {
            f.tabs.clear(); // nothing pinned: plain vanilla look
        }
    }

    // ------------------------------------------------------------------ geometry

    /** Places every item: columns as wide as their widest window, rows as tall as their tallest, group centred. */
    static Map<Long, int[]> compute(List<Item> items, int screenW, int screenH, boolean tabs) {
        Map<Long, int[]> out = new HashMap<>();
        if (items.isEmpty()) {
            return out;
        }
        int minC = Integer.MAX_VALUE, maxC = Integer.MIN_VALUE, minR = Integer.MAX_VALUE, maxR = Integer.MIN_VALUE;
        for (Item it : items) {
            minC = Math.min(minC, it.col());
            maxC = Math.max(maxC, it.col());
            minR = Math.min(minR, it.row());
            maxR = Math.max(maxR, it.row());
        }
        int[] colW = new int[maxC - minC + 1];
        int[] rowH = new int[maxR - minR + 1];
        for (Item it : items) {
            colW[it.col() - minC] = Math.max(colW[it.col() - minC], it.w());
            rowH[it.row() - minR] = Math.max(rowH[it.row() - minR], it.h());
        }
        int[] colX = new int[colW.length];
        int[] rowY = new int[rowH.length];
        int totalW = offsets(colW, colX);
        int totalH = offsets(rowH, rowY);

        int top = tabs ? TAB_SPACE : 2;
        int x0 = (screenW - totalW) / 2;
        int y0 = Math.max(top, (screenH - totalH) / 2);
        for (Item it : items) {
            int c = it.col() - minC;
            int r = it.row() - minR;
            int x = x0 + colX[c] + (colW[c] - it.w()) / 2;
            int y = y0 + rowY[r] + (rowH[r] - it.h()) / 2;
            out.put(it.key(), new int[] {x, y, it.w(), it.h()});
        }
        return out;
    }

    private static int offsets(int[] sizes, int[] pos) {
        int cursor = 0;
        boolean first = true;
        for (int i = 0; i < sizes.length; i++) {
            if (sizes[i] == 0) {
                pos[i] = cursor;
                continue;
            }
            if (!first) {
                cursor += GAP;
            }
            pos[i] = cursor;
            cursor += sizes[i];
            first = false;
        }
        return cursor;
    }

    static boolean fits(List<Item> items, int screenW, int screenH, boolean tabs) {
        if (items.size() <= 1) {
            return true;
        }
        Set<Integer> cols = new HashSet<>();
        Map<Integer, Integer> colW = new HashMap<>();
        Map<Integer, Integer> rowH = new HashMap<>();
        for (Item it : items) {
            cols.add(it.col());
            colW.merge(it.col(), it.w(), Math::max);
            rowH.merge(it.row(), it.h(), Math::max);
        }
        int totalW = colW.values().stream().mapToInt(Integer::intValue).sum() + GAP * (colW.size() - 1);
        int totalH = rowH.values().stream().mapToInt(Integer::intValue).sum() + GAP * (rowH.size() - 1);
        int reserve = cols.size() > 1 ? Config.CLIENT.reservedSideSpace.get() : 0;
        return totalW <= screenW - 2 * reserve && totalH + (tabs ? TAB_SPACE : 2) <= screenH - 2;
    }

    // ------------------------------------------------------------------ snapping

    /** A free cell the dragged window could snap to: where it lands, and how every window would look then. */
    record Zone(int col, int row, int[] rect, Frame preview) {}

    /** All free cells next to a visible window where {@code pinId} could go while everything still fits. */
    static List<Zone> zones(Frame f, long pinId, int activeW, int activeH) {
        Set<Long> occupied = new HashSet<>();
        List<int[]> sources = new ArrayList<>();
        for (Item it : f.items) {
            if (it.key() == pinId) {
                continue; // its current spot becomes free
            }
            occupied.add(cellKey(it.col(), it.row()));
            sources.add(new int[] {it.col(), it.row()});
        }
        occupied.add(cellKey(0, 0)); // the main cell is reserved for the tabbed window
        if (sources.isEmpty()) {
            sources.add(new int[] {0, 0});
        }
        List<Zone> out = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int[] s : sources) {
            for (int[] d : dirs) {
                int c = s[0] + d[0];
                int r = s[1] + d[1];
                long k = cellKey(c, r);
                // no rows above the main one: that is where the tabs live
                if (r < 0 || occupied.contains(k) || !seen.add(k)) {
                    continue;
                }
                Frame preview = simulate(f, pinId, new int[] {c, r}, activeW, activeH);
                if (preview == null) {
                    continue;
                }
                int[] rect = preview.rects.get(pinId);
                if (rect != null) {
                    out.add(new Zone(c, r, rect, preview));
                }
            }
        }
        return out;
    }

    private static long cellKey(int c, int r) {
        return ((long) c << 32) ^ (r & 0xffffffffL);
    }

    static void dock(long pinId, int col, int row) {
        CELLS.remove(pinId);
        CELLS.put(pinId, new int[] {col, row});
    }

    static void undock(long pinId) {
        CELLS.remove(pinId);
    }

    static void clear() {
        lastMain = ActiveStatePayload.NO_PIN;
        CELLS.clear();
    }

    /** Drops cells that no longer have a pin. */
    static void prune() {
        Iterator<Long> it = CELLS.keySet().iterator();
        while (it.hasNext()) {
            if (!ClientPins.PINS.containsKey(it.next())) {
                it.remove();
            }
        }
    }
}
