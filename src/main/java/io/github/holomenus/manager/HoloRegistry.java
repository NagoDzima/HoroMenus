package io.github.holomenus.manager;

import io.github.holomenus.HoloMenus;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Everything the Window Manager adds to the game. */
public final class HoloRegistry {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(HoloMenus.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(HoloMenus.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, HoloMenus.MODID);
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, HoloMenus.MODID);

    public static final DeferredBlock<WindowManagerBlock> WINDOW_MANAGER = BLOCKS.register("window_manager",
            () -> new WindowManagerBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(2.5f, 6f)
                    .sound(SoundType.METAL)
                    .requiresCorrectToolForDrops()
                    .lightLevel(state -> 4)));
    public static final DeferredItem<BlockItem> WINDOW_MANAGER_ITEM = ITEMS.registerSimpleBlockItem(WINDOW_MANAGER);

    @SuppressWarnings("DataFlowIssue") // the data fixer type is unused for mod block entities
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WindowManagerBlockEntity>> WINDOW_MANAGER_BE =
            BLOCK_ENTITIES.register("window_manager",
                    () -> BlockEntityType.Builder.of(WindowManagerBlockEntity::new, WINDOW_MANAGER.get()).build(null));

    public static final DeferredHolder<MenuType<?>, MenuType<ManagerMenu>> MANAGER_MENU =
            MENUS.register("window_manager", () -> IMenuTypeExtension.create(ManagerMenu::new));

    private HoloRegistry() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        MENUS.register(modBus);
        modBus.addListener(HoloRegistry::creativeTab);
    }

    private static void creativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            event.accept(WINDOW_MANAGER_ITEM.get());
        }
    }
}
