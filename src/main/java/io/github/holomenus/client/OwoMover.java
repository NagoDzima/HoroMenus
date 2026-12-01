package io.github.holomenus.client;

import com.mojang.logging.LogUtils;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.client.gui.screens.Screen;
import org.slf4j.Logger;

/**
 * Moves owo-lib screens (Oritech and others). Their panel is laid out by owo's UI adapter, not by leftPos, so
 * moving leftPos alone moved only the slots. Here the adapter itself is moved too (its moveAndResize lays the
 * panel out again, and owo puts every slot back relative to leftPos), so panel and slots move together.
 * Done by reflection (owo is optional); if anything is missing, {@link #available} says no and the window
 * simply stays where owo put it.
 */
final class OwoMover {
    private static final Logger LOG = LogUtils.getLogger();
    /** How far we moved each screen's adapter from where owo put it. */
    private static final Map<Screen, int[]> OFFSET = new WeakHashMap<>();
    private static boolean failed;
    @Nullable private static Field adapterField;
    @Nullable private static Method moveAndResize;

    private OwoMover() {}

    /** Can this owo screen be moved? */
    static boolean available(Screen s) {
        return adapter(s) != null;
    }

    /** owo just (re)built the screen at its own place: forget our offset. */
    static void reset(Screen s) {
        OFFSET.remove(s);
    }

    /** Moves the panel by (dx, dy); the caller moves leftPos / topPos by the same amount. */
    static boolean shift(Screen s, int dx, int dy) {
        Object adapter = adapter(s);
        if (adapter == null || moveAndResize == null) {
            return false;
        }
        int[] o = OFFSET.computeIfAbsent(s, k -> new int[2]);
        try {
            moveAndResize.invoke(adapter, o[0] + dx, o[1] + dy, s.width, s.height);
            o[0] += dx;
            o[1] += dy;
            return true;
        } catch (Throwable t) {
            fail(t);
            return false;
        }
    }

    @Nullable
    private static Object adapter(Screen s) {
        if (failed) {
            return null;
        }
        try {
            if (adapterField == null) {
                for (Class<?> c = s.getClass(); c != null && adapterField == null; c = c.getSuperclass()) {
                    if (c.getName().equals("io.wispforest.owo.ui.base.BaseOwoHandledScreen")) {
                        adapterField = c.getDeclaredField("uiAdapter");
                        adapterField.setAccessible(true);
                    }
                }
                if (adapterField == null) {
                    return null; // not an owo handled screen
                }
            }
            if (!adapterField.getDeclaringClass().isInstance(s)) {
                return null;
            }
            Object adapter = adapterField.get(s);
            if (adapter != null && moveAndResize == null) {
                moveAndResize = adapter.getClass().getMethod("moveAndResize", int.class, int.class, int.class, int.class);
            }
            return adapter;
        } catch (Throwable t) {
            fail(t);
            return null;
        }
    }

    private static void fail(Throwable t) {
        if (!failed) {
            failed = true;
            LOG.warn("Holo Menus: cannot move owo-lib screens, they will stay in place", t);
        }
    }
}
