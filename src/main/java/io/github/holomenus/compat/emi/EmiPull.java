package io.github.holomenus.compat.emi;

import dev.emi.emi.api.recipe.handler.EmiRecipeHandler;
import dev.emi.emi.api.recipe.handler.StandardRecipeHandler;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;

/**
 * Puts {@link PullingEmiHandler} around EMI's standard fill handlers (crafting table, inventory, furnaces...).
 * EMI keeps them in an internal map, so this uses reflection; if EMI changes, it just does nothing.
 */
public final class EmiPull {
    private static Field handlersField;
    private static boolean failed;

    private EmiPull() {}

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void install() {
        if (failed) {
            return;
        }
        try {
            if (handlersField == null) {
                handlersField = Class.forName("dev.emi.emi.registry.EmiRecipeFiller").getField("handlers");
            }
            Map<?, List<EmiRecipeHandler<?>>> map = (Map<?, List<EmiRecipeHandler<?>>>) handlersField.get(null);
            if (map == null) {
                return;
            }
            for (List<EmiRecipeHandler<?>> list : map.values()) {
                for (int i = 0; i < list.size(); i++) {
                    EmiRecipeHandler<?> h = list.get(i);
                    if (h instanceof StandardRecipeHandler<?> standard) {
                        list.set(i, new PullingEmiHandler(standard));
                    }
                }
            }
        } catch (Throwable t) {
            failed = true;
            com.mojang.logging.LogUtils.getLogger().warn("Holo Menus: could not hook EMI recipe fill, pulling from pinned chests is off for EMI", t);
        }
    }
}
