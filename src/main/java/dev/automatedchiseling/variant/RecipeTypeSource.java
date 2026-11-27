package dev.automatedchiseling.variant;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import dev.automatedchiseling.AutomatedChiseling;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;

/**
 * A workstation whose recipes take one item and give one stack, one way: the stonecutter, and the woodcutters and
 * sawmills of other mods (DESIGN.md §2). Each input item is a group of its own: the input, then everything its recipes
 * make, with their counts. The tool is the workstation's own block, found by id, so a workstation of a mod that isn't
 * installed simply has no tool and no recipes: no class of that mod is ever touched.
 */
public final class RecipeTypeSource implements VariantSource {
    private final String id;
    private final Identifier recipeType;
    private final Set<Identifier> tools;
    /** Made per input item, by group key and result. */
    private final Map<String, Map<Item, Integer>> counts = new HashMap<>();

    public RecipeTypeSource(String id, Identifier recipeType, Set<Identifier> tools) {
        this.id = id;
        this.recipeType = recipeType;
        this.tools = Set.copyOf(tools);
    }

    /** The vanilla stonecutter: its own recipes and every mod's stonecutting recipes. */
    public static RecipeTypeSource stonecutter() {
        return new RecipeTypeSource("stonecutter", Identifier.withDefaultNamespace("stonecutting"),
                Set.of(BuiltInRegistries.ITEM.getKey(Items.STONECUTTER)));
    }

    @Override
    public String id() {
        return this.id;
    }

    @Override
    public boolean isTool(ItemStack stack) {
        return !stack.isEmpty() && this.tools.contains(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    @Override
    public List<Group> build(MinecraftServer server) {
        this.counts.clear();
        Map<Item, LinkedHashMap<Item, Integer>> byInput = new LinkedHashMap<>();
        for (RecipeHolder<?> holder : server.getRecipeManager().getRecipes()) {
            Recipe<?> recipe = holder.value();
            Identifier type = BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType());
            if (!this.recipeType.equals(type)) {
                continue;
            }
            List<Ingredient> ingredients = recipe.placementInfo().ingredients();
            if (ingredients.size() != 1) {
                continue;
            }
            ingredients.getFirst().items().map(Holder::value).forEach(input -> {
                ItemStack made = result(recipe, input);
                if (!made.isEmpty() && made.getItem() != input && made.getComponentsPatch().isEmpty()) {
                    byInput.computeIfAbsent(input, k -> new LinkedHashMap<>()).merge(made.getItem(), made.getCount(), Math::max);
                }
            });
        }
        List<Group> groups = new ArrayList<>();
        for (Map.Entry<Item, LinkedHashMap<Item, Integer>> e : byInput.entrySet()) {
            String key = this.id + ":" + BuiltInRegistries.ITEM.getKey(e.getKey());
            List<Item> members = new ArrayList<>();
            members.add(e.getKey());
            members.addAll(e.getValue().keySet());
            this.counts.put(key, e.getValue());
            groups.add(new Group(key, this.id, members, true));
        }
        return groups;
    }

    /** What a recipe makes from one {@code input}; empty if it can't say (a recipe that wants another kind of input). */
    @SuppressWarnings("unchecked")
    private static ItemStack result(Recipe<?> recipe, Item input) {
        try {
            return ((Recipe<SingleRecipeInput>) recipe).assemble(new SingleRecipeInput(new ItemStack(input)));
        } catch (RuntimeException e) {
            AutomatedChiseling.LOGGER.debug("Recipe {} can't be read as one item in, one stack out", recipe, e);
            return ItemStack.EMPTY;
        }
    }

    @Override
    public Conversion convert(Group group, Item from, Item to, int count) {
        int each = this.counts.getOrDefault(group.key(), Map.of()).getOrDefault(to, 1);
        return new Conversion(count, count * each);
    }
}
