package dev.automatedchiseling.variant;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

import dev.automatedchiseling.AutomatedChiseling;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import dev.automatedchiseling.legacy.recipe.RecipeHolder;
import dev.automatedchiseling.legacy.recipe.SingleRecipeInput;

/**
 * A workstation whose recipes take one kind of item and give one stack, one way: the stonecutter, and the woodcutters and
 * sawmills of other mods (DESIGN.md §2). Each input item is a group of its own: the input, then everything its recipes
 * make. A recipe may want more than one of its input ("inputCount", as Nemo's Woodcutter's and Sawmill's do); a
 * conversion then takes whole lots of it. The tools are the workstation's own blocks, found by id, so a workstation of a
 * mod that isn't installed has no tool and no recipes: no class of that mod is ever touched.
 */
public final class RecipeTypeSource implements VariantSource {
    private final String id;
    private final ResourceLocation recipeType;
    private final Predicate<ResourceLocation> tools;
    /** Per group key and result: how many of the input one craft takes, and how many it makes. */
    private final Map<String, Map<Item, int[]>> ratios = new HashMap<>();
    private final Map<Class<?>, Method> inputCounts = new HashMap<>();

    public RecipeTypeSource(String id, ResourceLocation recipeType, Predicate<ResourceLocation> tools) {
        this.id = id;
        this.recipeType = recipeType;
        this.tools = tools;
    }

    /** Tools by exact id. */
    public static Predicate<ResourceLocation> ids(ResourceLocation... ids) {
        Set<ResourceLocation> set = Set.of(ids);
        return set::contains;
    }

    /** Tools by namespace and the end of the path (a workstation with a block per wood: "oak_woodcutter", ...). */
    public static Predicate<ResourceLocation> family(String namespace, String suffix) {
        return id -> id.getNamespace().equals(namespace) && id.getPath().endsWith(suffix);
    }

    private static ResourceLocation id(String namespace, String path) {
        return new ResourceLocation(namespace, path);
    }

    /** The vanilla stonecutter: its own recipes and every mod's stonecutting recipes. */
    public static RecipeTypeSource stonecutter() {
        return new RecipeTypeSource("stonecutter", new ResourceLocation("stonecutting"), ids(BuiltInRegistries.ITEM.getKey(Items.STONECUTTER)));
    }

    /** The woodcutter workstations (DESIGN.md §2, "Woodcutter workstations are covered too"). */
    public static List<RecipeTypeSource> woodcutters() {
        return List.of(
                new RecipeTypeSource("nemos_woodcutter", id("nemos_woodcutter", "woodcutting"), family("nemos_woodcutter", "woodcutter")),   // 26.3: one per wood; 26.1.2: one "woodcutter"
                new RecipeTypeSource("sawmill", id("sawmill", "woodcutting"), ids(id("sawmill", "sawmill"))),
                new RecipeTypeSource("corail_woodcutter", id("corail_woodcutter", "woodcutting"), family("corail_woodcutter", "woodcutter")),
                new RecipeTypeSource("woodworks", id("woodworks", "sawing"), family("woodworks", "sawmill")));
    }

    @Override
    public String id() {
        return this.id;
    }

    @Override
    public boolean isTool(ItemStack stack) {
        return !stack.isEmpty() && this.tools.test(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    @Override
    public List<Group> build(MinecraftServer server) {
        this.ratios.clear();
        Map<Item, LinkedHashMap<Item, int[]>> byInput = new LinkedHashMap<>();
        for (RecipeHolder<?> holder : dev.automatedchiseling.legacy.recipe.Recipes.everything(server.getRecipeManager())) {
            Recipe<?> recipe = holder.value();
            if (!this.recipeType.equals(BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType()))) {
                continue;
            }
            List<Ingredient> ingredients = recipe.getIngredients();
            if (ingredients.size() != 1) {
                continue;
            }
            int in = inputCount(recipe);
            java.util.Arrays.stream(dev.automatedchiseling.legacy.J21.first(ingredients).getItems()).map(ItemStack::getItem).distinct().forEach(input -> {
                ItemStack made = result(recipe, input, server.registryAccess());
                if (!made.isEmpty() && made.getItem() != input && dev.automatedchiseling.legacy.component.DataComponentPatch.of(made).isEmpty()) {
                    // The best rate if two recipes make the same thing.
                    byInput.computeIfAbsent(input, k -> new LinkedHashMap<>()).merge(made.getItem(), new int[] {in, made.getCount()},
                            (a, b) -> (long) b[1] * a[0] > (long) a[1] * b[0] ? b : a);
                }
            });
        }
        List<Group> groups = new ArrayList<>();
        for (Map.Entry<Item, LinkedHashMap<Item, int[]>> e : byInput.entrySet()) {
            String key = this.id + ":" + BuiltInRegistries.ITEM.getKey(e.getKey());
            List<Item> members = new ArrayList<>();
            members.add(e.getKey());
            members.addAll(e.getValue().keySet());
            this.ratios.put(key, e.getValue());
            groups.add(new Group(key, this.id, members, true));
        }
        return groups;
    }

    /** How many of its input a recipe takes: its own "inputCount" if it has one, else one. */
    private int inputCount(Recipe<?> recipe) {
        Method m = this.inputCounts.computeIfAbsent(recipe.getClass(), c -> {
            for (String name : new String[] {"inputCount", "getInputCount"}) {
                try {
                    Method found = c.getMethod(name);
                    if (found.getReturnType() == int.class) {
                        return found;
                    }
                } catch (NoSuchMethodException ignored) {
                    // try the next name
                }
            }
            return null;
        });
        if (m == null) {
            return 1;
        }
        try {
            return Math.max(1, (int) m.invoke(recipe));
        } catch (ReflectiveOperationException | RuntimeException e) {
            return 1;
        }
    }

    /** What a recipe makes from {@code input}; empty if it can't say (a recipe that wants another kind of input). */
    @SuppressWarnings("unchecked")
    private static ItemStack result(Recipe<?> recipe, Item input, net.minecraft.core.RegistryAccess registries) {
        try {
            return ((Recipe<SingleRecipeInput>) recipe).assemble(new SingleRecipeInput(new ItemStack(input, 64)), registries);
        } catch (RuntimeException e) {
            AutomatedChiseling.LOGGER.debug("Recipe {} can't be read as one item in, one stack out", recipe, e);
            return ItemStack.EMPTY;
        }
    }

    @Override
    public Conversion convert(Group group, Item from, Item to, int count) {
        int[] r = this.ratios.getOrDefault(group.key(), Map.of()).getOrDefault(to, new int[] {1, 1});
        int lots = count / r[0];
        return new Conversion(lots * r[0], lots * r[1]);
    }
}
