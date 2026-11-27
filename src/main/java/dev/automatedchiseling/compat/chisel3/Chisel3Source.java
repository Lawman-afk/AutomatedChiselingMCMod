package dev.automatedchiseling.compat.chisel3;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import io.github.chiselteam.chisel.api.ChiselAPI;
import io.github.chiselteam.chisel.api.family.Variant;
import io.github.chiselteam.chisel.api.family.VariantFamily;
import io.github.chiselteam.chisel.registry.ChiselItemAbilities;

import dev.automatedchiseling.variant.Group;
import dev.automatedchiseling.variant.VariantSource;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Chisel 3 (docs/research/chipped_chiselmodern.md, "Chisel 3"): any item that can do its chisel action is a tool (its
 * iron, diamond and obsidian chisels, and other mods' that say so); each variant family (from code, add-ons and its
 * datapack registry) is a group, its shown variants in its order; one for one. Loaded only when Chisel 3 is (Compat, by
 * its own class: two other mods share its mod id).
 */
public final class Chisel3Source implements VariantSource {
    @Override
    public String id() {
        return "chisel3";
    }

    @Override
    public boolean isTool(ItemStack stack) {
        return !stack.isEmpty() && stack.canPerformAction(ChiselItemAbilities.CHISEL);
    }

    @Override
    public List<Group> build(MinecraftServer server) {
        List<Group> groups = new ArrayList<>();
        for (VariantFamily family : ChiselAPI.getFamilies(server.registryAccess())) {
            Set<Item> members = new LinkedHashSet<>();
            for (Variant variant : family.getVariants()) {
                Item item = variant.getBlock().asItem();
                if (item != Items.AIR) {
                    members.add(item);
                }
            }
            if (members.size() >= 2) {
                groups.add(new Group(id() + ":" + family.getFamilyName(), id(), new ArrayList<>(members), false));
            }
        }
        return groups;
    }
}
