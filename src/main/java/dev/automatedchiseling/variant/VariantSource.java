package dev.automatedchiseling.variant;

import java.util.List;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * One chisel mod, workstation or recipe type the machine can work with (DESIGN.md §2): which items are its tools, and
 * its groups. A source for a mod is registered only while that mod is loaded (its class never loads otherwise).
 */
public interface VariantSource {
    /** Short and stable: the first part of its groups' keys, saved in machines. */
    String id();

    /** Whether this item, in a tool slot, lets the machine use this source's groups. */
    boolean isTool(ItemStack stack);

    /** Every group, from the server's current data (on start and on each datapack reload). */
    List<Group> build(MinecraftServer server);

    /**
     * How much of {@code count} {@code from} it takes to make {@code to}, and how many that makes ({@link Conversion}):
     * by default one for one. Called only for a pair the group {@link Group#converts converts}.
     */
    default Conversion convert(Group group, Item from, Item to, int count) {
        return new Conversion(count, count);
    }

    /** {@code used} of the input made {@code made} of the output. */
    record Conversion(int used, int made) {
        public static final Conversion NONE = new Conversion(0, 0);
    }
}
