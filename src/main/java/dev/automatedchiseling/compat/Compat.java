package dev.automatedchiseling.compat;

import dev.automatedchiseling.AutomatedChiseling;
import dev.automatedchiseling.variant.VariantSource;
import dev.automatedchiseling.variant.Variants;
import net.neoforged.fml.ModList;

/**
 * Registers a source for each chisel mod that is installed (DESIGN.md §2). Each is named by its class name, so its
 * class (which uses that mod's own classes) is loaded only when its mod is there. A mod is known by its own package, not
 * by its mod id alone: three chisel mods share the id "chisel".
 */
public final class Compat {
    private Compat() {}

    public static void register() {
        add("rechiseled", "com.supermartijn642.rechiseled.api.chiseling.ChiselingRecipeManager", "rechiseled.RechiseledSource");
    }

    /** Registers {@code source} (in this package) if mod {@code modId} is loaded and has {@code marker}, its own class. */
    private static void add(String modId, String marker, String source) {
        if (!ModList.get().isLoaded(modId)) {
            return;
        }
        try {
            Class.forName(marker, false, Compat.class.getClassLoader());
            Variants.register((VariantSource) Class.forName(Compat.class.getPackageName() + "." + source).getConstructor().newInstance());
            AutomatedChiseling.LOGGER.info("Chisel support on: {}", modId);
        } catch (ReflectiveOperationException | LinkageError | ClassCastException e) {
            AutomatedChiseling.LOGGER.warn("Chisel support for {} left off: its version doesn't have what it needs", modId, e);
        }
    }
}
