package dev.automatedchiseling.registry;

import dev.automatedchiseling.AutomatedChiseling;
import dev.automatedchiseling.machine.ChiselingMachineBlock;
import dev.automatedchiseling.machine.ChiselingMachineBlockEntity;
import dev.automatedchiseling.machine.ChiselingMachineMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import dev.automatedchiseling.port.transfer.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Everything the mod adds: one block, its item, its block entity and its menu. */
public final class ACRegistry {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(AutomatedChiseling.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(AutomatedChiseling.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, AutomatedChiseling.MODID);
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, AutomatedChiseling.MODID);

    public static final DeferredBlock<ChiselingMachineBlock> MACHINE = BLOCKS.registerBlock("chiseling_machine", ChiselingMachineBlock::new,
            net.minecraft.world.level.block.state.BlockBehaviour.Properties.of().mapColor(MapColor.METAL).lightLevel(s -> s.getValue(ChiselingMachineBlock.ACTIVE) ? 7 : 0).strength(3.5f, 6.0f).requiresCorrectToolForDrops().sound(SoundType.METAL));
    public static final DeferredItem<BlockItem> MACHINE_ITEM = ITEMS.registerSimpleBlockItem(MACHINE);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ChiselingMachineBlockEntity>> MACHINE_ENTITY =
            BLOCK_ENTITIES.register("chiseling_machine", () -> net.minecraft.world.level.block.entity.BlockEntityType.Builder.of(ChiselingMachineBlockEntity::new, MACHINE.get()).build(null));
    public static final DeferredHolder<MenuType<?>, MenuType<ChiselingMachineMenu>> MACHINE_MENU =
            MENUS.register("chiseling_machine", () -> IMenuTypeExtension.create(ChiselingMachineMenu::client));

    private ACRegistry() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        MENUS.register(modBus);
        modBus.addListener(ACRegistry::capabilities);
        modBus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
                event.accept(MACHINE_ITEM.get());
            }
        });
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.Item.BLOCK, MACHINE_ENTITY.get(), ChiselingMachineBlockEntity::itemsFor);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, MACHINE_ENTITY.get(), ChiselingMachineBlockEntity::energyFor);
    }
}
