package dev.automatedchiseling.compat.chiselmodern;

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
 * Chisel Modern (docs/research/chipped_chiselmodern.md, "Chisel Modern"): its groups are item tags
 * {@code chisel:carving/<group>} (its own CarvingHelper reads them the same way, and packs add to them with plain tags),
 * each in its tag's order; one for one. Its tools are its iron, diamond and hi-tech chisels and any item of its
 * IChiselItem interface. Read through tags and names only, so nothing of the mod is compiled against: the same code
 * serves every version it exists on. Loaded only when Chisel Modern is (Compat, by its own class: two other mods share
 * its mod id).
 */
public final class ChiselModernSource implements VariantSource {
    private static final String NAMESPACE = "chisel", PREFIX = "carving/";
    private final Class<?> chiselItem = find("com.leclowndu93150.chisel.api.IChiselItem");

    @Override
    public String id() {
        return "chiselmodern";
    }

    @Override
    public boolean isTool(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        if (this.chiselItem != null && this.chiselItem.isInstance(stack.getItem())) {
            return true;
        }
        var key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return key.getNamespace().equals(NAMESPACE) && key.getPath().endsWith("_chisel");
    }

    @Override
    public List<Group> build(MinecraftServer server) {
        List<Group> groups = new ArrayList<>();
        BuiltInRegistries.ITEM.getTags().map(com.mojang.datafixers.util.Pair::getSecond).forEach(tag -> {
            var name = tag.key().location();
            if (!name.getNamespace().equals(NAMESPACE) || !name.getPath().startsWith(PREFIX)) {
                return;
            }
            Set<Item> members = new LinkedHashSet<>();
            for (Holder<Item> holder : (HolderSet<Item>) tag) {
                members.add(holder.value());
            }
            if (members.size() >= 2) {
                groups.add(new Group(id() + ":" + name.getPath().substring(PREFIX.length()), id(), new ArrayList<>(members), false));
            }
        });
        return groups;
    }

    private static Class<?> find(String name) {
        try {
            return Class.forName(name, false, ChiselModernSource.class.getClassLoader());
        } catch (ClassNotFoundException e) {
            return null;
        }
    }
}
