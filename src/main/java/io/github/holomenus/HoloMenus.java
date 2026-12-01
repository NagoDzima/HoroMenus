package io.github.holomenus;

import io.github.holomenus.network.Network;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;

/**
 * Holo Menus: other players see a curved, vanilla-styled live copy
 * of the GUI you have open, floating around your character.
 * Your own screen stays completely vanilla (JEI / EMI keep working).
 */
@Mod(HoloMenus.MODID)
public final class HoloMenus {
    public static final String MODID = "holomenus";

    public HoloMenus(IEventBus modBus, ModContainer container) {
        modBus.addListener(Network::register);
        io.github.holomenus.manager.HoloRegistry.register(modBus);
        container.registerConfig(ModConfig.Type.CLIENT, Config.CLIENT_SPEC);
        container.registerConfig(ModConfig.Type.SERVER, Config.SERVER_SPEC);
    }
}
