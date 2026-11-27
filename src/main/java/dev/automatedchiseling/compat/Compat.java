package dev.automatedchiseling.compat;

import dev.automatedchiseling.AutomatedChiseling;
import dev.automatedchiseling.variant.VariantSource;
import dev.automatedchiseling.variant.Variants;
import net.minecraftforge.fml.ModList;

/**
 * Registers a source for each chisel mod that is installed (DESIGN.md §2). Each is named by its class name, so its
 * class (which uses that mod's own classes) is loaded only when its mod is there. A mod is known by its own package, not
 * by its mod id alone: three chisel mods share the id "chisel".
 */
public final class Compat {
    private Compat() {}

    public static void register() {
        add("rechiseled", "com.supermartijn642.rechiseled.api.chiseling.ChiselingRecipeManager", "rechiseled.RechiseledSource");
        // The three "chisel" mods: told apart by their own classes.
        add("chisel", "com.periut.chisel.block.ChiselGroupLookup", "chiselreborn.ChiselRebornSource");
        add("chisel", "io.github.chiselteam.chisel.api.ChiselAPI", "chisel3.Chisel3Source");
        add("chisel", "com.leclowndu93150.chisel.carving.CarvingHelper", "chiselmodern.ChiselModernSource");
        // Read from tags and data alone (no class of theirs is used): known by their mod ids.
        add("chipped", null, "chipped.ChippedSource");
        // Builder's Delight and Architect's Chisel share one data folder: one source for both (whichever is there).
        if (!add("buildersdelight", null, "chiseldata.ChiselDataSource")) {
            add("architectschisel", null, "chiseldata.ChiselDataSource");
        }
    }

    /** Registers {@code source} (in this package), and says so, if mod {@code modId} is loaded and has {@code marker}, its own class (null: any mod of that id). */
    private static boolean add(String modId, String marker, String source) {
        if (!ModList.get().isLoaded(modId)) {
            return false;
        }
        if (marker != null) {
            try {
                Class.forName(marker, false, Compat.class.getClassLoader());
            } catch (ClassNotFoundException e) {
                return false;                           // another mod of that id (three chisel mods share "chisel")
            }
        }
        try {
            Variants.register((VariantSource) Class.forName(Compat.class.getPackageName() + "." + source).getConstructor().newInstance());
            AutomatedChiseling.LOGGER.info("Chisel support on: {}", modId);
            return true;
        } catch (ReflectiveOperationException | LinkageError | ClassCastException e) {
            AutomatedChiseling.LOGGER.warn("Chisel support for {} left off: its version doesn't have what it needs", modId, e);
            return false;
        }
    }
}
