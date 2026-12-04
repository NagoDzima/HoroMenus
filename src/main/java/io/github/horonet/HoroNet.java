package io.github.horonet;

import io.github.horonet.network.Network;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;

/**
 * HoroNet: other players see a curved, vanilla-styled live copy
 * of the GUI you have open, floating around your character.
 * Your own screen stays completely vanilla (JEI / EMI keep working).
 */
@Mod(HoroNet.MODID)
public final class HoroNet {
    public static final String MODID = "horonet";

    public HoroNet(IEventBus modBus, ModContainer container) {
        modBus.addListener(Network::register);
        io.github.horonet.terminal.HoroRegistry.register(modBus);
        container.registerConfig(ModConfig.Type.CLIENT, Config.CLIENT_SPEC);
        container.registerConfig(ModConfig.Type.SERVER, Config.SERVER_SPEC);
    }
}
