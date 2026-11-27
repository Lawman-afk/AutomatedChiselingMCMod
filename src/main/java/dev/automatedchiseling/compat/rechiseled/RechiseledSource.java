package dev.automatedchiseling.compat.rechiseled;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.supermartijn642.rechiseled.api.chiseling.ChiselingBlockShape;
import com.supermartijn642.rechiseled.api.chiseling.ChiselingEntry;
import com.supermartijn642.rechiseled.api.chiseling.ChiselingRecipe;
import com.supermartijn642.rechiseled.api.chiseling.ChiselingRecipeManager;
import com.supermartijn642.rechiseled.api.chiseling.ItemWithWorth;
import com.supermartijn642.rechiseled.api.chiseling.conversion.ChiselingConversionHelper;

import dev.automatedchiseling.variant.Group;
import dev.automatedchiseling.variant.VariantSource;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Rechiseled (docs/research/rechiseled_chiselreborn.md §1): its chisel is the tool; each chiseling recipe is a group,
 * its members every entry's items in Rechiseled's own order (block, stairs, slab; regular then connecting), turned
 * into one another by worth (a slab is half a block) through Rechiseled's own conversion helper. Loaded only when
 * Rechiseled is (Compat); its classes are never touched otherwise.
 */
public final class RechiseledSource implements VariantSource {
    private static final ResourceLocation CHISEL = ResourceLocation.fromNamespaceAndPath("rechiseled", "chisel");
    private static final ChiselingBlockShape[] SHAPES = {ChiselingBlockShape.BLOCK, ChiselingBlockShape.STAIRS, ChiselingBlockShape.SLAB};

    @Override
    public String id() {
        return "rechiseled";
    }

    @Override
    public boolean isTool(ItemStack stack) {
        return !stack.isEmpty() && CHISEL.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    @Override
    public List<Group> build(MinecraftServer server) {
        List<Group> groups = new ArrayList<>();
        for (ChiselingRecipe recipe : ChiselingRecipeManager.get(false).getAllRecipes()) {
            Set<Item> members = new LinkedHashSet<>();
            for (ChiselingEntry entry : recipe.entries()) {
                for (ChiselingBlockShape shape : SHAPES) {
                    add(members, entry.getRegularItem(shape));
                    add(members, entry.getConnectingItem(shape));
                }
            }
            if (members.size() >= 2) {
                Item first = members.iterator().next();
                groups.add(new Group(id() + ":" + BuiltInRegistries.ITEM.getKey(first), id(), new ArrayList<>(members), false));
            }
        }
        return groups;
    }

    private static void add(Set<Item> members, ItemWithWorth item) {
        if (item != null && item.item() != null) {
            members.add(item.item());
        }
    }

    @Override
    public Conversion convert(Group group, Item from, Item to, int count) {
        ChiselingRecipe recipe = ChiselingRecipeManager.get(false).getRecipeForItem(from);
        if (recipe == null || !recipe.contains(to)) {
            return Conversion.NONE;
        }
        ItemWithWorth a = recipe.getWorth(from), b = recipe.getWorth(to);
        if (a == null || b == null) {
            return Conversion.NONE;
        }
        com.supermartijn642.rechiseled.api.chiseling.conversion.ConversionResult r = ChiselingConversionHelper.convert(count, a, b);
        return new Conversion(r.numberOfConversions(), r.result());
    }
}
