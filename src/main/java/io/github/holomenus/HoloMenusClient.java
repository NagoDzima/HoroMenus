package io.github.holomenus;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/** Client-only entry point: adds the "Config" button in the mod list. */
@Mod(value = HoloMenus.MODID, dist = Dist.CLIENT)
public final class HoloMenusClient {
    public HoloMenusClient(net.neoforged.bus.api.IEventBus modBus, ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        modBus.addListener((net.neoforged.neoforge.client.event.RegisterMenuScreensEvent event) ->
                event.register(io.github.holomenus.manager.HoloRegistry.MANAGER_MENU.get(),
                        io.github.holomenus.client.ManagerScreen::new));
    }
}
