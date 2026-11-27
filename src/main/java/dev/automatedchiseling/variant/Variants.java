package dev.automatedchiseling.variant;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import dev.automatedchiseling.AutomatedChiseling;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Every variant source and their groups (DESIGN.md §2, §4). The server builds its catalog from the sources on start and
 * on each datapack reload, and sends it to players; each client keeps the copy it was sent ({@link #client}), so the
 * picker needs nothing of the chisel mods' own client data.
 */
public final class Variants {
    private static final List<VariantSource> SOURCES = new ArrayList<>();
    private static Catalog server = Catalog.EMPTY;
    private static Catalog client = Catalog.EMPTY;

    private Variants() {}

    /** Adds a source (in order: a block in groups of two sources is chiseled by the first that has a choice for it). */
    public static void register(VariantSource source) {
        SOURCES.add(source);
    }

    public static List<VariantSource> sources() {
        return SOURCES;
    }

    public static @Nullable VariantSource source(String id) {
        for (VariantSource s : SOURCES) {
            if (s.id().equals(id)) {
                return s;
            }
        }
        return null;
    }

    /** Which sources some tool in {@code tools} opens. */
    public static List<String> activeSources(Iterable<ItemStack> tools) {
        List<String> active = new ArrayList<>();
        for (VariantSource s : SOURCES) {
            for (ItemStack tool : tools) {
                if (s.isTool(tool)) {
                    active.add(s.id());
                    break;
                }
            }
        }
        return active;
    }

    /** Whether some source counts this item as its tool. */
    public static boolean isTool(ItemStack stack) {
        for (VariantSource s : SOURCES) {
            if (s.isTool(stack)) {
                return true;
            }
        }
        return false;
    }

    /** Rebuilds the server's catalog from every source (a source that fails is left out and logged, never fatal). */
    public static void rebuild(MinecraftServer server) {
        List<Group> groups = new ArrayList<>();
        for (VariantSource s : SOURCES) {
            try {
                List<Group> built = s.build(server);
                groups.addAll(built);
                AutomatedChiseling.LOGGER.info("Variant source {}: {} groups", s.id(), built.size());
            } catch (RuntimeException | LinkageError e) {
                AutomatedChiseling.LOGGER.error("Variant source {} failed to build its groups; it is left out", s.id(), e);
            }
        }
        Variants.server = new Catalog(groups);
    }

    public static Catalog server() {
        return server;
    }

    public static Catalog client() {
        return client;
    }

    public static void setClient(Catalog catalog) {
        client = catalog;
    }

    /** The groups of one side, looked up by key and by the items that can go in. */
    public static final class Catalog {
        public static final Catalog EMPTY = new Catalog(List.of());

        private final Map<String, Group> byKey = new LinkedHashMap<>();
        private final Map<Item, List<Group>> byInput = new HashMap<>();

        public Catalog(Collection<Group> groups) {
            for (Group g : groups) {
                if (g.members().size() < 2 || this.byKey.putIfAbsent(g.key(), g) != null) {
                    continue;
                }
                for (Item item : g.oneWay() ? List.of(dev.automatedchiseling.legacy.J21.first(g.members())) : g.members()) {
                    this.byInput.computeIfAbsent(item, k -> new ArrayList<>()).add(g);
                }
            }
        }

        public Collection<Group> groups() {
            return this.byKey.values();
        }

        public @Nullable Group group(String key) {
            return this.byKey.get(key);
        }

        /** The groups {@code item} can go into, of the given sources only, in source order. */
        public List<Group> groupsFor(Item item, List<String> sources) {
            List<Group> all = this.byInput.getOrDefault(item, List.of());
            List<Group> out = new ArrayList<>();
            for (String source : sources) {
                for (Group g : all) {
                    if (g.source().equals(source)) {
                        out.add(g);
                    }
                }
            }
            return out;
        }
    }
}
