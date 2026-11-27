package dev.automatedchiseling.gametest;

import java.util.List;

import appeng.api.crafting.IPatternDetails;
import appeng.api.implementations.blockentities.ICraftingMachine;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import dev.automatedchiseling.machine.ChiselingMachineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

/**
 * AE2's tests (run with -PwithAE2): the machine answers as a crafting machine, and takes processing patterns as a
 * pattern provider hands them over, two patterns of one block on one machine making each its own output.
 */
final class Ae2Tests {
    private static final BlockPos AT = new BlockPos(4, 1, 4);

    private Ae2Tests() {}

    /** A processing pattern: {@code count} of {@code in} into {@code made} of {@code out}. */
    private static IPatternDetails pattern(Item in, int count, Item out, int made) {
        GenericStack input = new GenericStack(AEItemKey.of(in), 1);
        IPatternDetails.IInput slot = new IPatternDetails.IInput() {
            @Override
            public GenericStack[] getPossibleInputs() {
                return new GenericStack[] {input};
            }

            @Override
            public long getMultiplier() {
                return count;
            }

            @Override
            public boolean isValid(AEKey key, Level level) {
                return key.equals(input.what());
            }

            @Override
            public AEKey getRemainingKey(AEKey template) {
                return null;
            }
        };
        return new IPatternDetails() {
            @Override
            public AEItemKey getDefinition() {
                return AEItemKey.of(Items.PAPER);
            }

            @Override
            public IInput[] getInputs() {
                return new IInput[] {slot};
            }

            @Override
            public GenericStack[] getOutputs() {
                return new GenericStack[] {new GenericStack(AEItemKey.of(out), made)};
            }
        };
    }

    private static KeyCounter[] inputs(Item in, int count) {
        KeyCounter k = new KeyCounter();
        k.add(AEItemKey.of(in), count);
        return new KeyCounter[] {k};
    }

    private static int inChest(ChestBlockEntity chest, Item item) {
        int n = 0;
        for (int i = 0; i < chest.getContainerSize(); i++) {
            n += chest.getItem(i).is(item) ? chest.getItem(i).getCount() : 0;
        }
        return n;
    }

    static void register() {
        ACGameTests.test("ae2_two_patterns_on_one_machine", 60, h -> {
            ChiselingMachineBlockEntity m = ACGameTests.machine(h, null);           // no choices: the patterns say what to make
            h.setBlock(AT.west(), Blocks.CHEST);                                       // where the provider would be
            ICraftingMachine cm = h.getLevel().getBlockEntity(h.absolutePos(AT)).getCapability(appeng.capabilities.Capabilities.CRAFTING_MACHINE, Direction.WEST).orElse(null);
            h.assertTrue(cm != null && cm.acceptsPlans(), "the machine is an AE2 crafting machine that takes plans");
            h.assertTrue(!cm.pushPattern(pattern(Items.STONE, 64, Items.GRANITE, 64), inputs(Items.STONE, 64), Direction.WEST),
                    "a pattern no tool can make is turned down");
            h.assertTrue(cm.pushPattern(pattern(Items.STONE, 64, Items.STONE_BRICKS, 64), inputs(Items.STONE, 64), Direction.WEST),
                    "64 stone into 64 stone bricks is taken");
            h.runAfterDelay(5, () -> {
                h.assertTrue(cm.pushPattern(pattern(Items.STONE, 32, Items.STONE_SLAB, 64), inputs(Items.STONE, 32), Direction.WEST),
                        "then 32 stone into 64 slabs, on the same machine");
                h.runAfterDelay(5, () -> {
                    ChestBlockEntity chest = (ChestBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(AT.west()));
                    h.assertTrue(inChest(chest, Items.STONE_BRICKS) == 64 && inChest(chest, Items.STONE_SLAB) == 64,
                            "both jobs came back: " + inChest(chest, Items.STONE_BRICKS) + " bricks, " + inChest(chest, Items.STONE_SLAB) + " slabs");
                    h.assertTrue(m.choices().isEmpty(), "and the machine's own choices are untouched");
                    h.succeed();
                });
            });
        });
    }
}
