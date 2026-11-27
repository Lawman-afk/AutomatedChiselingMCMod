package dev.automatedchiseling.gametest;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

import dev.automatedchiseling.AutomatedChiseling;
import dev.automatedchiseling.machine.ChiselingMachineBlockEntity;
import dev.automatedchiseling.machine.MachineStatus;
import dev.automatedchiseling.machine.SideConfig;
import dev.automatedchiseling.registry.ACRegistry;
import dev.automatedchiseling.variant.Group;
import dev.automatedchiseling.variant.Variants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import dev.automatedchiseling.port.transfer.item.ItemResource;
import dev.automatedchiseling.port.transfer.transaction.Transaction;

/**
 * Every behaviour of the machine as a GameTest (DESIGN.md §9), with the vanilla stonecutter as the tool (no chisel mod
 * needed): each chisel mod's own tests come with its source. Run with {@code gradlew runGameTestServer}.
 */
public final class ACGameTests {
    static final ResourceLocation FLOOR = new ResourceLocation(AutomatedChiseling.MODID, "gametest/floor_16");
    /** Stone's stonecutter group: stone bricks one for one, stone slabs two for one. */
    static final String STONE = "stonecutter:minecraft:stone";
    private static final BlockPos AT = new BlockPos(4, 1, 4);

    public record TestSpec(String name, ResourceLocation structure, int maxTicks, Consumer<GameTestHelper> body) {}

    private static final List<TestSpec> SPECS = new ArrayList<>();

    static {
        test("stonecutter_groups", 20, h -> {
            Group g = Variants.server().group(STONE);
            h.assertTrue(g != null, "stone has a stonecutter group");
            h.assertTrue(g.oneWay() && dev.automatedchiseling.legacy.J21.first(g.members()) == Items.STONE, "it is one way, from stone");
            h.assertTrue(g.members().contains(Items.STONE_BRICKS) && g.members().contains(Items.STONE_SLAB), "it makes stone bricks and slabs");
            h.succeed();
        });

        test("converts_whole_stack", 40, h -> {
            ChiselingMachineBlockEntity m = machine(h, Items.STONE_BRICKS);
            m.inventory().setItem(ChiselingMachineBlockEntity.INPUT, new ItemStack(Items.STONE, 64));
            h.runAfterDelay(ChiselingMachineBlockEntity.TICKS + 3, () -> {
                h.assertTrue(m.inventory().getItem(ChiselingMachineBlockEntity.INPUT).isEmpty(), "the whole stack went in");
                h.assertTrue(count(m, Items.STONE_BRICKS) == 64, "64 stone bricks came out, not " + count(m, Items.STONE_BRICKS));
                h.assertTrue(m.energy().stored() == ChiselingMachineBlockEntity.ENERGY_CAPACITY - 64 * ChiselingMachineBlockEntity.ENERGY_PER_ITEM,
                        "it took " + ChiselingMachineBlockEntity.ENERGY_PER_ITEM + " FE a block");
                h.succeed();
            });
        });

        test("slabs_two_per_block", 40, h -> {
            ChiselingMachineBlockEntity m = machine(h, Items.STONE_SLAB);
            m.inventory().setItem(ChiselingMachineBlockEntity.INPUT, new ItemStack(Items.STONE, 64));
            h.runAfterDelay(ChiselingMachineBlockEntity.TICKS + 3, () -> {
                h.assertTrue(count(m, Items.STONE_SLAB) == 128, "64 stone made 128 slabs over both outputs, not " + count(m, Items.STONE_SLAB));
                h.succeed();
            });
        });

        test("partial_when_outputs_full", 40, h -> {
            ChiselingMachineBlockEntity m = machine(h, Items.STONE_BRICKS);
            m.inventory().setItem(ChiselingMachineBlockEntity.OUTPUT_A, new ItemStack(Items.STONE_BRICKS, 60));
            m.inventory().setItem(ChiselingMachineBlockEntity.OUTPUT_B, new ItemStack(Items.DIRT, 64));
            m.inventory().setItem(ChiselingMachineBlockEntity.INPUT, new ItemStack(Items.STONE, 64));
            h.runAfterDelay(ChiselingMachineBlockEntity.TICKS * 2 + 3, () -> {
                h.assertTrue(count(m, Items.STONE_BRICKS) == 64, "only the 4 that fit were made");
                h.assertTrue(m.inventory().getItem(ChiselingMachineBlockEntity.INPUT).getCount() == 60, "the rest stayed in the input");
                h.assertTrue(m.status() == MachineStatus.OUTPUT_FULL, "it says the output is full, not " + m.status());
                h.succeed();
            });
        });

        test("no_choice_no_work", 30, h -> {
            ChiselingMachineBlockEntity m = machine(h, null);
            m.inventory().setItem(ChiselingMachineBlockEntity.INPUT, new ItemStack(Items.STONE, 64));
            h.runAfterDelay(ChiselingMachineBlockEntity.TICKS + 3, () -> {
                h.assertTrue(m.inventory().getItem(ChiselingMachineBlockEntity.INPUT).getCount() == 64, "nothing was chiseled");
                h.assertTrue(m.status() == MachineStatus.NO_CHOICE, "it asks for a choice, not " + m.status());
                h.succeed();
            });
        });

        test("no_tool_no_work", 30, h -> {
            ChiselingMachineBlockEntity m = machine(h, Items.STONE_BRICKS);
            m.inventory().setItem(0, ItemStack.EMPTY);
            m.inventory().setItem(ChiselingMachineBlockEntity.INPUT, new ItemStack(Items.STONE, 64));
            h.runAfterDelay(ChiselingMachineBlockEntity.TICKS + 3, () -> {
                h.assertTrue(m.inventory().getItem(ChiselingMachineBlockEntity.INPUT).getCount() == 64, "nothing was chiseled");
                h.assertTrue(m.status() == MachineStatus.NO_TOOL, "it asks for a tool, not " + m.status());
                h.succeed();
            });
        });

        test("no_power_no_work", 30, h -> {
            ChiselingMachineBlockEntity m = machine(h, Items.STONE_BRICKS);
            m.energy().consume(m.energy().stored());
            m.inventory().setItem(ChiselingMachineBlockEntity.INPUT, new ItemStack(Items.STONE, 64));
            h.runAfterDelay(ChiselingMachineBlockEntity.TICKS + 3, () -> {
                h.assertTrue(m.inventory().getItem(ChiselingMachineBlockEntity.INPUT).getCount() == 64, "nothing was chiseled");
                h.assertTrue(m.status() == MachineStatus.NO_POWER, "it says it has no power, not " + m.status());
                h.succeed();
            });
        });

        test("tool_row_takes_only_tools", 20, h -> {
            ChiselingMachineBlockEntity m = machine(h, null);
            h.assertTrue(m.inventory().canPlaceItem(1, new ItemStack(Items.STONECUTTER)), "a stonecutter goes in the tool row");
            h.assertTrue(!m.inventory().canPlaceItem(1, new ItemStack(Items.STONE)), "stone doesn't");
            h.assertTrue(!m.inventory().canPlaceItem(ChiselingMachineBlockEntity.OUTPUT_A, new ItemStack(Items.STONE)), "nothing goes in the outputs");
            h.succeed();
        });

        test("pipes_put_in_only_what_it_has_a_choice_for", 20, h -> {
            ChiselingMachineBlockEntity m = machine(h, null);
            h.assertTrue(insert(m, Direction.UP, Items.STONE, 64) == 0, "no choice for stone yet: pipes can't put it in");
            m.choose(STONE, Items.STONE_BRICKS);
            h.assertTrue(insert(m, Direction.UP, Items.GRANITE, 64) == 0, "granite has no choice: refused");
            h.assertTrue(insert(m, Direction.UP, Items.STONECUTTER, 1) == 0, "pipes never reach the tool row");
            h.assertTrue(insert(m, Direction.UP, Items.STONE, 64) == 64, "with a choice, stone goes in");
            h.succeed();
        });

        test("one_choice_per_group", 50, h -> {
            ChiselingMachineBlockEntity m = machine(h, Items.STONE_BRICKS);
            m.choose("stonecutter:minecraft:granite", Items.POLISHED_GRANITE);
            m.inventory().setItem(ChiselingMachineBlockEntity.INPUT, new ItemStack(Items.STONE, 16));
            h.runAfterDelay(ChiselingMachineBlockEntity.TICKS + 3, () -> {
                m.inventory().setItem(ChiselingMachineBlockEntity.INPUT, new ItemStack(Items.GRANITE, 16));
                h.runAfterDelay(ChiselingMachineBlockEntity.TICKS + 3, () -> {
                    h.assertTrue(count(m, Items.STONE_BRICKS) == 16 && count(m, Items.POLISHED_GRANITE) == 16,
                            "stone and granite each became their own choice");
                    h.succeed();
                });
            });
        });

        test("a_face_set_to_none_is_closed", 20, h -> {
            ChiselingMachineBlockEntity m = machine(h, null);
            m.changeSides(c -> c.cycleItems(SideConfig.Face.TOP, true, m.allowedItemModes()));    // Input & Output -> None
            h.assertTrue(m.sides().items(SideConfig.Face.TOP) == SideConfig.ItemMode.NONE, "the top is set to none");
            h.assertTrue(m.itemsFor(Direction.UP) == null, "nothing reaches the machine through it");
            h.succeed();
        });

        test("redstone_halts_it", 40, h -> {
            ChiselingMachineBlockEntity m = machine(h, Items.STONE_BRICKS);
            m.cycleRedstoneMode();                         // run with a signal
            m.inventory().setItem(ChiselingMachineBlockEntity.INPUT, new ItemStack(Items.STONE, 64));
            h.runAfterDelay(ChiselingMachineBlockEntity.TICKS + 3, () -> {
                h.assertTrue(count(m, Items.STONE_BRICKS) == 0 && m.status() == MachineStatus.REDSTONE, "no signal: halted");
                h.setBlock(AT.east(), Blocks.REDSTONE_BLOCK);
                h.runAfterDelay(ChiselingMachineBlockEntity.TICKS + 3, () -> {
                    h.assertTrue(count(m, Items.STONE_BRICKS) == 64, "with the signal it works");
                    h.succeed();
                });
            });
        });

        test("auto_eject_pushes_into_a_chest", 60, h -> {
            ChiselingMachineBlockEntity m = machine(h, Items.STONE_BRICKS);
            h.setBlock(AT.above(), Blocks.CHEST);
            m.changeSides(SideConfig::toggleAutoEject);
            m.inventory().setItem(ChiselingMachineBlockEntity.INPUT, new ItemStack(Items.STONE, 64));
            h.runAfterDelay(40, () -> {
                ChestBlockEntity chest = (ChestBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(AT.above()));
                int inChest = 0;
                for (int i = 0; i < chest.getContainerSize(); i++) {
                    inChest += chest.getItem(i).is(Items.STONE_BRICKS) ? chest.getItem(i).getCount() : 0;
                }
                h.assertTrue(inChest == 64, "the chest above got the 64 stone bricks, not " + inChest);
                h.succeed();
            });
        });

        test("switched_off_it_holds", 40, h -> {
            ChiselingMachineBlockEntity m = machine(h, Items.STONE_BRICKS);
            m.setEnabled(false);
            m.inventory().setItem(ChiselingMachineBlockEntity.INPUT, new ItemStack(Items.STONE, 64));
            h.runAfterDelay(ChiselingMachineBlockEntity.TICKS + 3, () -> {
                h.assertTrue(count(m, Items.STONE_BRICKS) == 0 && m.status() == MachineStatus.OFF, "off: nothing chiseled");
                h.assertTrue(!m.offerJob(new ItemStack(Items.STONE, 64), Items.STONE_BRICKS, 64, Direction.WEST), "off: no jobs taken");
                m.choose(STONE, Items.STONE_SLAB);                   // the reason to switch it off: a new choice first
                m.setEnabled(true);
                h.runAfterDelay(ChiselingMachineBlockEntity.TICKS + 3, () -> {
                    h.assertTrue(count(m, Items.STONE_SLAB) == 128, "back on, it made the new choice");
                    h.succeed();
                });
            });
        });

        // (Rechiseled's own check is in the Lab: Rechiseled loads no recipes in the GameTest server.)
        if (net.minecraftforge.fml.ModList.get().isLoaded("chisel")) {
            ModTests.chiselReborn();
            if (Variants.source("chisel3") != null) {
                ModTests.chisel3();
            }
            if (Variants.source("chiselmodern") != null) {
                ModTests.chiselModern();
            }
        }
        if (net.minecraftforge.fml.ModList.get().isLoaded("nemos_woodcutter")) {
            ModTests.nemos();
        }
        if (net.minecraftforge.fml.ModList.get().isLoaded("sawmill")) {
            ModTests.saws("sawmill_saws_a_stack", "sawmill", "sawmill", "sawmill");
        }
        if (net.minecraftforge.fml.ModList.get().isLoaded("corail_woodcutter")) {
            ModTests.saws("corail_woodcutter_saws_a_stack", "corail_woodcutter", "corail_woodcutter", "oak_woodcutter");
        }
        if (net.minecraftforge.fml.ModList.get().isLoaded("woodworks")) {
            ModTests.saws("woodworks_saws_a_stack", "woodworks", "woodworks", "sawmill");
        }
        if (net.minecraftforge.fml.ModList.get().isLoaded("chipped")) {
            ModTests.firstGroup("chipped_chisels_a_stack", "chipped", "chipped", "mason_table");
        }
        if (net.minecraftforge.fml.ModList.get().isLoaded("buildersdelight")) {
            ModTests.firstGroup("builders_delight_chisels_a_stack", "chiseldata", "buildersdelight", "iron_chisel");
        }
        if (net.minecraftforge.fml.ModList.get().isLoaded("architectschisel")) {
            ModTests.firstGroup("architects_chisel_chisels_a_stack", "chiseldata", "architectschisel", "iron_chisel");
        }
        if (net.minecraftforge.fml.ModList.get().isLoaded("ae2")) {
            Ae2Tests.register();
        }

        test("a_job_is_made_and_sent_back", 40, h -> {
            ChiselingMachineBlockEntity m = machine(h, null);         // no choice at all: a job doesn't need one
            h.setBlock(AT.west(), Blocks.CHEST);
            h.assertTrue(!m.offerJob(new ItemStack(Items.STONE, 64), Items.STONE_BRICKS, 63, Direction.WEST), "a job for the wrong amount is refused");
            h.assertTrue(!m.offerJob(new ItemStack(Items.STONE, 64), Items.GRANITE, 64, Direction.WEST), "a job no tool can do is refused");
            h.assertTrue(m.offerJob(new ItemStack(Items.STONE, 64), Items.STONE_SLAB, 128, Direction.WEST), "64 stone into 128 slabs is taken");
            h.assertTrue(!m.offerJob(new ItemStack(Items.STONE, 64), Items.STONE_BRICKS, 64, Direction.WEST), "a second job waits: refused");
            h.runAfterDelay(10, () -> {
                ChestBlockEntity chest = (ChestBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(AT.west()));
                int slabs = 0;
                for (int i = 0; i < chest.getContainerSize(); i++) {
                    slabs += chest.getItem(i).is(Items.STONE_SLAB) ? chest.getItem(i).getCount() : 0;
                }
                h.assertTrue(slabs == 128, "the 128 slabs went back, not " + slabs);
                h.assertTrue(!m.busyWithJob(), "and it is free again");
                h.succeed();
            });
        });
    }

    private ACGameTests() {}

    /** A machine at {@link #AT} with a stonecutter in its first tool slot, full of power, stone chosen as {@code target}. */
    static ChiselingMachineBlockEntity machine(GameTestHelper h, Item target) {
        h.setBlock(AT, ACRegistry.MACHINE.get().defaultBlockState());
        ChiselingMachineBlockEntity m = (ChiselingMachineBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(AT));
        m.inventory().setItem(0, new ItemStack(Items.STONECUTTER));
        m.energy().generate(ChiselingMachineBlockEntity.ENERGY_CAPACITY);
        if (target != null) {
            m.choose(STONE, target);
        }
        return m;
    }

    static int count(ChiselingMachineBlockEntity m, Item item) {
        int n = 0;
        for (int slot : new int[] {ChiselingMachineBlockEntity.OUTPUT_A, ChiselingMachineBlockEntity.OUTPUT_B}) {
            ItemStack s = m.inventory().getItem(slot);
            n += s.is(item) ? s.getCount() : 0;
        }
        return n;
    }

    /** What a pipe on {@code side} manages to put in. */
    static int insert(ChiselingMachineBlockEntity m, Direction side, Item item, int amount) {
        var handler = m.itemsFor(side);
        if (handler == null) {
            return 0;
        }
        try (Transaction t = Transaction.openRoot()) {
            int done = 0;
            for (int i = 0; i < handler.size(); i++) {
                done += handler.insert(i, ItemResource.of(item), amount - done, t);
            }
            t.commit();
            return done;
        }
    }

    static void test(String name, int maxTicks, Consumer<GameTestHelper> body) {
        SPECS.add(new TestSpec(name, FLOOR, maxTicks, body));
    }

    public static List<TestSpec> specs() {
        return Collections.unmodifiableList(SPECS);
    }
}
