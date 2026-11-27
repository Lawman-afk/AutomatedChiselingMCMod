package dev.automatedchiseling.gametest;

import java.util.List;

import dev.automatedchiseling.machine.ChiselingMachineBlockEntity;
import dev.automatedchiseling.variant.Group;
import dev.automatedchiseling.variant.Variants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Tests for the chisel mods and workstations, run when that mod is in the run (-PwithChiselReborn, -PwithNemos). */
final class ModTests {
    private ModTests() {}

    private static Item item(String namespace, String path) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(namespace, path));
    }

    /** Chisel Reborn: its chisel opens its groups; a whole stack of stone becomes another of its stone blocks, one for one. */
    static void chiselReborn() {
        if (!BuiltInRegistries.ITEM.containsKey(ResourceLocation.fromNamespaceAndPath("chisel", "chisel")) || Variants.source("chisel_reborn") == null) {
            return;                                            // another of the "chisel" mods
        }
        ACGameTests.test("chisel_reborn_chisels_a_stack", 40, h -> {
            List<Group> groups = Variants.server().groupsFor(Items.STONE, List.of("chisel_reborn"));
            h.assertTrue(!groups.isEmpty(), "stone has a Chisel Reborn group");
            Group g = groups.getFirst();
            Item target = g.members().stream().filter(i -> i != Items.STONE).findFirst().orElseThrow();
            ChiselingMachineBlockEntity m = ACGameTests.machine(h, null);
            m.inventory().setItem(0, ItemStack.EMPTY);
            m.inventory().setItem(1, new ItemStack(item("chisel", "chisel")));
            m.choose(g.key(), target);
            m.inventory().setItem(ChiselingMachineBlockEntity.INPUT, new ItemStack(Items.STONE, 64));
            h.runAfterDelay(ChiselingMachineBlockEntity.TICKS + 3, () -> {
                h.assertTrue(ACGameTests.count(m, target) == 64, "64 stone became 64 " + BuiltInRegistries.ITEM.getKey(target)
                        + ", not " + ACGameTests.count(m, target));
                h.succeed();
            });
        });
    }

    /** Nemo's Woodcutter: any of its woodcutters is a tool (26.1.2 has one for every wood); oak logs into planks at its rate (4 a log). */
    static void nemos() {
        ACGameTests.test("nemos_woodcutter_saws_a_stack", 40, h -> {
            Group g = Variants.server().group("nemos_woodcutter:minecraft:oak_log");
            h.assertTrue(g != null && g.members().contains(Items.OAK_PLANKS), "oak logs have a woodcutter group with planks");
            ChiselingMachineBlockEntity m = ACGameTests.machine(h, null);
            m.inventory().setItem(0, ItemStack.EMPTY);
            Item cutter = item("nemos_woodcutter", "birch_woodcutter");            // 26.3: one per wood; 26.1.2: one woodcutter
            m.inventory().setItem(1, new ItemStack(cutter == Items.AIR ? item("nemos_woodcutter", "woodcutter") : cutter));
            m.choose(g.key(), Items.OAK_PLANKS);
            m.inventory().setItem(ChiselingMachineBlockEntity.INPUT, new ItemStack(Items.OAK_LOG, 16));
            h.runAfterDelay(ChiselingMachineBlockEntity.TICKS + 3, () -> {
                int planks = ACGameTests.count(m, Items.OAK_PLANKS);
                h.assertTrue(planks == 64, "16 oak logs became 64 planks, not " + planks);
                h.succeed();
            });
        });
    }

    /** Chisel 3: its iron chisel opens its families; a stack of a family's first block becomes its second, one for one. */
    static void chisel3() {
        ACGameTests.test("chisel3_chisels_a_stack", 40, h -> {
            Group g = Variants.server().groups().stream().filter(x -> x.source().equals("chisel3")).findFirst().orElse(null);
            h.assertTrue(g != null, "Chisel 3 has families");
            Item from = g.members().get(0), to = g.members().get(1);
            ChiselingMachineBlockEntity m = ACGameTests.machine(h, null);
            m.inventory().setItem(0, ItemStack.EMPTY);
            m.inventory().setItem(1, new ItemStack(item("chisel", "chisel_iron")));
            m.choose(g.key(), to);
            m.inventory().setItem(ChiselingMachineBlockEntity.INPUT, new ItemStack(from, 64));
            h.runAfterDelay(ChiselingMachineBlockEntity.TICKS + 3, () -> {
                h.assertTrue(ACGameTests.count(m, to) == 64, "64 " + BuiltInRegistries.ITEM.getKey(from) + " became 64 "
                        + BuiltInRegistries.ITEM.getKey(to) + ", not " + ACGameTests.count(m, to));
                h.succeed();
            });
        });
    }

    /** Chisel Modern: its iron chisel opens its carving groups (its tags); a stack of a group's first block becomes its second. */
    static void chiselModern() {
        ACGameTests.test("chisel_modern_chisels_a_stack", 40, h -> {
            Group g = Variants.server().groups().stream().filter(x -> x.source().equals("chiselmodern")).findFirst().orElse(null);
            h.assertTrue(g != null, "Chisel Modern has carving groups");
            Item from = g.members().get(0), to = g.members().get(1);
            ChiselingMachineBlockEntity m = ACGameTests.machine(h, null);
            m.inventory().setItem(0, ItemStack.EMPTY);
            m.inventory().setItem(1, new ItemStack(item("chisel", "iron_chisel")));
            m.choose(g.key(), to);
            m.inventory().setItem(ChiselingMachineBlockEntity.INPUT, new ItemStack(from, 64));
            h.runAfterDelay(ChiselingMachineBlockEntity.TICKS + 3, () -> {
                h.assertTrue(ACGameTests.count(m, to) == 64, "64 " + BuiltInRegistries.ITEM.getKey(from) + " became 64 "
                        + BuiltInRegistries.ITEM.getKey(to) + ", not " + ACGameTests.count(m, to));
                h.succeed();
            });
        });
    }

    /** A woodcutter or sawmill mod (Sawmill, Corail Woodcutter, Woodworks): its block is a tool; oak logs into planks at its own rate. */
    static void saws(String test, String source, String toolNamespace, String toolPath) {
        ACGameTests.test(test, 40, h -> {
            Group g = Variants.server().group(source + ":minecraft:oak_log");
            h.assertTrue(g != null && g.members().contains(Items.OAK_PLANKS), "oak logs have a " + source + " group with planks");
            ChiselingMachineBlockEntity m = ACGameTests.machine(h, null);
            m.inventory().setItem(0, ItemStack.EMPTY);
            m.inventory().setItem(1, new ItemStack(item(toolNamespace, toolPath)));
            m.choose(g.key(), Items.OAK_PLANKS);
            m.inventory().setItem(ChiselingMachineBlockEntity.INPUT, new ItemStack(Items.OAK_LOG, 16));
            h.runAfterDelay(ChiselingMachineBlockEntity.TICKS + 3, () -> {
                int planks = ACGameTests.count(m, Items.OAK_PLANKS);
                h.assertTrue(planks >= 16 && m.inventory().getItem(ChiselingMachineBlockEntity.INPUT).isEmpty(),
                        "16 oak logs became planks (" + planks + "), the input used up");
                h.succeed();
            });
        });
    }

    /** Any source of groups any member of which converts to any other: a stack of its first group's first block becomes its second. */
    static void firstGroup(String test, String source, String toolNamespace, String toolPath) {
        ACGameTests.test(test, 40, h -> {
            Group g = Variants.server().groups().stream().filter(x -> x.source().equals(source)).findFirst().orElse(null);
            h.assertTrue(g != null, source + " has groups");
            Item from = g.members().get(0), to = g.members().get(1);
            ChiselingMachineBlockEntity m = ACGameTests.machine(h, null);
            m.inventory().setItem(0, ItemStack.EMPTY);
            m.inventory().setItem(1, new ItemStack(item(toolNamespace, toolPath)));
            m.choose(g.key(), to);
            m.inventory().setItem(ChiselingMachineBlockEntity.INPUT, new ItemStack(from, 64));
            h.runAfterDelay(ChiselingMachineBlockEntity.TICKS + 3, () -> {
                h.assertTrue(ACGameTests.count(m, to) == 64, "64 " + BuiltInRegistries.ITEM.getKey(from) + " became 64 "
                        + BuiltInRegistries.ITEM.getKey(to) + ", not " + ACGameTests.count(m, to));
                h.succeed();
            });
        });
    }
}
