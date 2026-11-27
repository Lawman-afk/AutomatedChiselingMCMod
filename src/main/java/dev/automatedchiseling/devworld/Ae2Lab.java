package dev.automatedchiseling.devworld;

import java.util.List;
import java.util.concurrent.Future;

import org.jspecify.annotations.Nullable;

import appeng.api.config.Actionable;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.GridHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IInWorldGridNodeHost;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.IPartItem;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.helpers.patternprovider.PatternProviderLogicHost;
import dev.automatedchiseling.AutomatedChiseling;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

/**
 * The Lab's AE2 corner (loaded only with AE2; devworld, left out of the jar): a working ME network, with a creative energy
 * cell, a controller, a 1k crafting CPU, a cable with a crafting terminal and a storage bus onto a chest of stone, and a
 * pattern provider holding two processing patterns (stone into stone bricks, stone into stone slabs), a Chiseling Machine
 * against it. The Lab asks the network for 64 stone bricks and checks they come back into the chest.
 */
final class Ae2Lab {
    private static @Nullable BlockPos controller, chest;
    private static @Nullable Future<ICraftingPlan> plan;

    private Ae2Lab() {}

    private static Block block(String path) {
        return BuiltInRegistries.BLOCK.get(new ResourceLocation("ae2", path));
    }

    @SuppressWarnings("unchecked")
    private static IPartItem<?> part(String path) {
        return (IPartItem<?>) BuiltInRegistries.ITEM.get(new ResourceLocation("ae2", path));
    }

    /**
     * Builds the corner in a row along x from {@code at} (z the row's line, the machine at its east end) and returns the
     * machine's place. {@code player} places the cable's parts, as a player would.
     */
    static BlockPos build(ServerLevel level, BlockPos at, ServerPlayer player) {
        level.setBlock(at, block("creative_energy_cell").defaultBlockState(), 3);
        controller = at.east();
        level.setBlock(controller, block("controller").defaultBlockState(), 3);
        level.setBlock(controller.above(), block("1k_crafting_storage").defaultBlockState(), 3);
        BlockPos cable = controller.east();
        PartHelper.setPart(level, cable, null, player, part("fluix_glass_cable"));
        PartHelper.setPart(level, cable, Direction.NORTH, player, part("crafting_terminal"));
        PartHelper.setPart(level, cable, Direction.UP, player, part("storage_bus"));
        chest = cable.above();
        level.setBlock(chest, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH), 3);
        if (((Object) level.getBlockEntity(chest)) instanceof ChestBlockEntity c) {
            for (int i = 0; i < 6; i++) {
                c.setItem(i, new ItemStack(Items.STONE, 64));
            }
        }
        BlockPos provider = cable.east();
        level.setBlock(provider, block("pattern_provider").defaultBlockState(), 3);
        if (((Object) level.getBlockEntity(provider)) instanceof PatternProviderLogicHost host) {
            var patterns = host.getLogic().getPatternInv();
            patterns.setItemDirect(0, encode(Items.STONE, 64, Items.STONE_BRICKS, 64));
            patterns.setItemDirect(1, encode(Items.STONE, 32, Items.STONE_SLAB, 64));
            host.getLogic().updatePatterns();
        }
        return provider.east();
    }

    private static ItemStack encode(Item in, int count, Item out, int made) {
        return PatternDetailsHelper.encodeProcessingPattern(new GenericStack[] {new GenericStack(AEItemKey.of(in), count)},
                new GenericStack[] {new GenericStack(AEItemKey.of(out), made)});
    }

    /** A node on the network, as a terminal's: the planner works for a requester that has one. */
    private static @Nullable IGridNode node(ServerLevel level) {
        IInWorldGridNodeHost host = controller == null ? null : GridHelper.getNodeHost(level, controller);
        for (Direction d : Direction.values()) {
            IGridNode n = host == null ? null : host.getGridNode(d);
            if (n != null) {
                return n;
            }
        }
        return null;
    }

    private static IActionSource source(ServerLevel level) {
        IGridNode n = node(level);
        return n == null ? IActionSource.empty() : IActionSource.ofMachine(() -> n);
    }

    private static @Nullable IGrid grid(ServerLevel level) {
        if (controller == null) {
            return null;
        }
        IInWorldGridNodeHost host = GridHelper.getNodeHost(level, controller);
        for (Direction d : Direction.values()) {                 // (a controller hands out its node by side)
            IGridNode node = host == null ? null : host.getGridNode(d);
            if (node != null) {
                return node.getGrid();
            }
        }
        return null;
    }

    /** Asks the network to work out how to make 64 stone bricks (the job is sent once that is done: {@link #tick}). */
    static void request(ServerLevel level) {
        IGrid grid = grid(level);
        if (grid == null) {
            AutomatedChiseling.LOGGER.warn("Lab: no ME network to ask");
            return;
        }
        AutomatedChiseling.LOGGER.info("Lab: the ME network holds {} stone, can craft stone bricks: {}, CPUs: {}, powered: {}",
                grid.getStorageService().getInventory().extract(AEItemKey.of(Items.STONE), Long.MAX_VALUE, Actionable.SIMULATE, IActionSource.empty()),
                grid.getCraftingService().isCraftable(AEItemKey.of(Items.STONE_BRICKS)), grid.getCraftingService().getCpus().size(),
                grid.getEnergyService().isNetworkPowered());
        IActionSource src = source(level);
        plan = grid.getCraftingService().beginCraftingCalculation(level, () -> src, AEItemKey.of(Items.STONE_BRICKS), 64,
                CalculationStrategy.REPORT_MISSING_ITEMS);
    }

    /** Sends the job once its plan is worked out. */
    static void tick(ServerLevel level) {
        if (plan == null || !plan.isDone()) {
            return;
        }
        try {
            ICraftingPlan p = plan.get();
            StringBuilder missing = new StringBuilder(), used = new StringBuilder();
            p.missingItems().forEach(e -> missing.append(' ').append(e.getKey()).append('x').append(e.getLongValue()));
            p.usedItems().forEach(e -> used.append(' ').append(e.getKey()).append('x').append(e.getLongValue()));
            AutomatedChiseling.LOGGER.info("Lab: AE2 plan: missing{}, used{}, bytes {}, simulation {}", missing, used, p.bytes(), p.simulation());
            IGrid grid = grid(level);
            if (grid != null) {
                var result = grid.getCraftingService().submitJob(p, null, null, false, source(level));
                AutomatedChiseling.LOGGER.info("Lab: AE2 job for 64 stone bricks: {}", result.successful() ? "sent" : result.errorCode());
            }
        } catch (Exception e) {
            AutomatedChiseling.LOGGER.warn("Lab: the AE2 job could not be worked out", e);
        }
        plan = null;
    }

    /** How many stone bricks the network holds (in the chest behind its storage bus). */
    static long bricks(ServerLevel level) {
        IGrid grid = grid(level);
        return grid == null ? -1 : grid.getStorageService().getInventory().extract(AEItemKey.of(Items.STONE_BRICKS), Long.MAX_VALUE,
                Actionable.SIMULATE, IActionSource.empty());
    }
}
