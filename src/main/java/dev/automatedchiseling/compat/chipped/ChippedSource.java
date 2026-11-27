package dev.automatedchiseling.compat.chipped;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import dev.automatedchiseling.variant.Group;
import dev.automatedchiseling.variant.VariantSource;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Chipped (docs/research/chipped_chiselmodern.md, "Chipped"): each of its groups is an item tag {@code chipped:<group>}
 * (its benches' recipes list those tags), in the tag's order; one for one, free. Any of its seven benches, or of its hand
 * tools, is a tool for every group: so it is on 1.21.1, and here on 1.20.1 too (DESIGN.md §2). Read through tags and
 * names only, so nothing of the mod is compiled against.
 */
public final class ChippedSource implements VariantSource {
    private static final String NAMESPACE = "chipped";
    private static final Set<String> TOOLS = Set.of("botanist_workbench", "glassblower", "carpenters_table", "loom_table",
            "mason_table", "alchemy_bench", "tinkering_table", "watering_can", "alchemy_book", "saw", "needles", "chisel", "multimeter");

    @Override
    public String id() {
        return "chipped";
    }

    @Override
    public boolean isTool(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        var key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return key.getNamespace().equals(NAMESPACE) && TOOLS.contains(key.getPath());
    }

    @Override
    public List<Group> build(MinecraftServer server) {
        List<Group> groups = new ArrayList<>();
        BuiltInRegistries.ITEM.getTags().map(com.mojang.datafixers.util.Pair::getSecond).forEach(tag -> {
            var name = tag.key().location();
            if (!name.getNamespace().equals(NAMESPACE)) {
                return;
            }
            Set<Item> members = new LinkedHashSet<>();
            for (Holder<Item> holder : (HolderSet<Item>) tag) {
                members.add(holder.value());
            }
            if (members.size() >= 2) {
                groups.add(new Group(id() + ":" + name.getPath(), id(), new ArrayList<>(members), false));
            }
        });
        return groups;
    }
}
