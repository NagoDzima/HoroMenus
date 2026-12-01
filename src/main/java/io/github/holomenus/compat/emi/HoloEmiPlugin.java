package io.github.holomenus.compat.emi;

import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.widget.Bounds;
import io.github.holomenus.client.ScreenHandler;

/** Tells EMI where our extra windows and tabs are, so its panels move out of the way. Loaded only if EMI is installed. */
@EmiEntrypoint
public class HoloEmiPlugin implements EmiPlugin {
    @Override
    public void register(EmiRegistry registry) {
        registry.addGenericExclusionArea((screen, consumer) -> {
            for (int[] r : ScreenHandler.exclusionAreas()) {
                consumer.accept(new Bounds(r[0], r[1], r[2], r[3]));
            }
        });
    }
}
