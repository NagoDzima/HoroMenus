package io.github.horonet.terminal;

import io.github.horonet.HoroNet;
import io.github.horonet.lan.NetBlock;
import io.github.horonet.lan.NetIndex;
import io.github.horonet.lan.NetNodeBlockEntity;
import io.github.horonet.lan.RouterBlockEntity;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Everything HoroNet adds to the game: the network blocks, the terminal, and their creative tab. */
public final class HoroRegistry {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(HoroNet.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(HoroNet.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, HoroNet.MODID);
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, HoroNet.MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, HoroNet.MODID);

    private static BlockBehaviour.Properties machine() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL)
                .strength(2.5f, 6f)
                .sound(SoundType.METAL)
                .requiresCorrectToolForDrops()
                .lightLevel(state -> 4);
    }

    public static final DeferredBlock<NetBlock> ROUTER = BLOCKS.register("router", () -> new NetBlock(machine(), NetIndex.Kind.ROUTER));
    public static final DeferredBlock<NetBlock> REPEATER = BLOCKS.register("repeater", () -> new NetBlock(machine(), NetIndex.Kind.REPEATER));
    public static final DeferredBlock<NetBlock> DHCP_SERVER = BLOCKS.register("dhcp_server", () -> new NetBlock(machine(), NetIndex.Kind.DHCP));
    public static final DeferredBlock<NetBlock> DNS_SERVER = BLOCKS.register("dns_server", () -> new NetBlock(machine(), NetIndex.Kind.DNS));
    public static final DeferredBlock<TerminalBlock> TERMINAL = BLOCKS.register("terminal", () -> new TerminalBlock(machine()));

    public static final DeferredBlock<io.github.horonet.scenario.ScenarioBlock> SCENARIO = BLOCKS.register("scenario_controller",
            () -> new io.github.horonet.scenario.ScenarioBlock(machine()));

    public static final DeferredItem<BlockItem> ROUTER_ITEM = ITEMS.registerSimpleBlockItem(ROUTER);
    public static final DeferredItem<BlockItem> REPEATER_ITEM = ITEMS.registerSimpleBlockItem(REPEATER);
    public static final DeferredItem<BlockItem> DHCP_ITEM = ITEMS.registerSimpleBlockItem(DHCP_SERVER);
    public static final DeferredItem<BlockItem> DNS_ITEM = ITEMS.registerSimpleBlockItem(DNS_SERVER);
    public static final DeferredItem<BlockItem> TERMINAL_ITEM = ITEMS.registerSimpleBlockItem(TERMINAL);
    public static final DeferredItem<BlockItem> SCENARIO_ITEM = ITEMS.registerSimpleBlockItem(SCENARIO);
    public static final DeferredItem<ManualItem> MANUAL = ITEMS.registerItem("manual", ManualItem::new,
            new net.minecraft.world.item.Item.Properties().stacksTo(1));

    @SuppressWarnings("DataFlowIssue") // the data fixer type is unused for mod block entities
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RouterBlockEntity>> ROUTER_BE =
            BLOCK_ENTITIES.register("router",
                    () -> BlockEntityType.Builder.of(RouterBlockEntity::new, ROUTER.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<NetNodeBlockEntity>> NET_NODE_BE =
            BLOCK_ENTITIES.register("net_node", () -> BlockEntityType.Builder.of(NetNodeBlockEntity::new,
                    REPEATER.get(), DHCP_SERVER.get(), DNS_SERVER.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TerminalBlockEntity>> TERMINAL_BE =
            BLOCK_ENTITIES.register("terminal",
                    () -> BlockEntityType.Builder.of(TerminalBlockEntity::new, TERMINAL.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<io.github.horonet.scenario.ScenarioBlockEntity>> SCENARIO_BE =
            BLOCK_ENTITIES.register("scenario_controller", () -> BlockEntityType.Builder.of(
                    io.github.horonet.scenario.ScenarioBlockEntity::new, SCENARIO.get()).build(null));

    public static final DeferredHolder<MenuType<?>, MenuType<ManagerMenu>> MANAGER_MENU =
            MENUS.register("terminal", () -> IMenuTypeExtension.create(ManagerMenu::new));

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("horonet",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.horonet"))
                    .icon(() -> new ItemStack(ROUTER_ITEM.get()))
                    .displayItems((params, out) -> {
                        out.accept(MANUAL.get());
                        for (DeferredItem<BlockItem> i : List.of(ROUTER_ITEM, REPEATER_ITEM, DHCP_ITEM, DNS_ITEM, TERMINAL_ITEM, SCENARIO_ITEM)) {
                            out.accept(i.get());
                        }
                    })
                    .build());

    private HoroRegistry() {}

    public static void register(IEventBus modBus) {
        // worlds from Holo Menus 0.9: the Window Manager became the Network Terminal
        ResourceLocation old = ResourceLocation.fromNamespaceAndPath("holomenus", "window_manager");
        ResourceLocation now = ResourceLocation.fromNamespaceAndPath(HoroNet.MODID, "terminal");
        BLOCKS.addAlias(old, now);
        ITEMS.addAlias(old, now);
        BLOCK_ENTITIES.addAlias(old, now);
        MENUS.addAlias(old, now);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        MENUS.register(modBus);
        TABS.register(modBus);
    }
}
