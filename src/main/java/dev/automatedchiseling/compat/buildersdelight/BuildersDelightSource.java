package dev.automatedchiseling.compat.buildersdelight;

import java.io.Reader;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.automatedchiseling.AutomatedChiseling;
import dev.automatedchiseling.variant.Group;
import dev.automatedchiseling.variant.VariantSource;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Builder's Delight (docs/research/coverage_survey.md): its groups are data files {@code data/<ns>/chisel/<group>.json},
 * {@code {"variants": ["minecraft:andesite", ...]}}, which datapacks and other mods add to; each is a group in its file's
 * order, one for one. Its tool is its iron chisel. Read from the server's data, so nothing of the mod is compiled
 * against (files of the same folder without "variants", another mod's, are passed over).
 */
public final class BuildersDelightSource implements VariantSource {
    @Override
    public String id() {
        return "buildersdelight";
    }

    @Override
    public boolean isTool(ItemStack stack) {
        return !stack.isEmpty() && BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(Identifier.fromNamespaceAndPath("buildersdelight", "iron_chisel"));
    }

    @Override
    public List<Group> build(MinecraftServer server) {
        List<Group> groups = new ArrayList<>();
        Map<Identifier, Resource> files = new TreeMap<>(server.getResourceManager().listResources("chisel", id -> id.getPath().endsWith(".json")));
        for (Map.Entry<Identifier, Resource> file : files.entrySet()) {
            try (Reader reader = file.getValue().openAsReader()) {
                JsonElement json = JsonParser.parseReader(reader);
                if (!(json instanceof JsonObject object) || !object.has("variants") || !object.get("variants").isJsonArray()) {
                    continue;
                }
                Set<Item> members = new LinkedHashSet<>();
                for (JsonElement v : object.getAsJsonArray("variants")) {
                    Identifier id = Identifier.tryParse(v.getAsString());
                    Item item = id == null ? Items.AIR : BuiltInRegistries.ITEM.getValue(id);
                    if (item != Items.AIR) {
                        members.add(item);
                    }
                }
                if (members.size() >= 2) {
                    String path = file.getKey().getPath();
                    String name = file.getKey().getNamespace() + "/" + path.substring("chisel/".length(), path.length() - ".json".length());
                    groups.add(new Group(id() + ":" + name, id(), new ArrayList<>(members), false));
                }
            } catch (Exception e) {
                AutomatedChiseling.LOGGER.warn("Builder's Delight group {} left out: {}", file.getKey(), e.toString());
            }
        }
        return groups;
    }
}
