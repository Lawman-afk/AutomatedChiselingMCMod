package dev.automatedchiseling.compat.chiselreborn;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.periut.chisel.block.ChiselGroupLookup;

import dev.automatedchiseling.variant.Group;
import dev.automatedchiseling.variant.VariantSource;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Chisel Reborn (docs/research/rechiseled_chiselreborn.md §2): its chisel is the tool; its groups are built in code when
 * the mod loads, the same on both sides; one for one. Members are kept to blocks, as its own screen does (its data
 * puts a few plain items in groups). Loaded only when Chisel Reborn is (Compat, by its own class: two other mods share
 * its mod id).
 */
public final class ChiselRebornSource implements VariantSource {
    private static final ResourceLocation CHISEL = ResourceLocation.fromNamespaceAndPath("chisel", "chisel");

    @Override
    public String id() {
        return "chisel_reborn";
    }

    @Override
    public boolean isTool(ItemStack stack) {
        return !stack.isEmpty() && CHISEL.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    @Override
    public List<Group> build(MinecraftServer server) {
        List<Group> groups = new ArrayList<>();
        for (Iterator<String> names = ChiselGroupLookup.getGroupNameIterator(); names.hasNext(); ) {
            String name = names.next();
            Set<Item> members = new LinkedHashSet<>();
            for (Item item : ChiselGroupLookup.getBlocksInGroup(name)) {
                if (item instanceof BlockItem) {
                    members.add(item);
                }
            }
            if (members.size() >= 2) {
                groups.add(new Group(id() + ":" + name, id(), new ArrayList<>(members), false));
            }
        }
        return groups;
    }
}
