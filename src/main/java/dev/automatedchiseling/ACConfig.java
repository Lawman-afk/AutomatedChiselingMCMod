package dev.automatedchiseling;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * The server config, config/automatedchiseling-synced.toml (DESIGN.md §7, sent to every player who joins): the machine's speed and
 * power. Read through {@link #get}, which falls back to the default where the config isn't loaded (a client's copy of a
 * machine before it has joined a world).
 */
public final class ACConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.IntValue ENERGY_CAPACITY, ENERGY_INPUT, ENERGY_PER_ITEM, TICKS_PER_OPERATION;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.comment("The Chiseling Machine").push("machine");
        ENERGY_CAPACITY = b.comment("How much energy (FE) it holds.").defineInRange("energyCapacity", 20_000, 0, 100_000_000);
        ENERGY_INPUT = b.comment("How much energy (FE) a tick it takes in.").defineInRange("energyInput", 1_000, 0, 100_000_000);
        ENERGY_PER_ITEM = b.comment("Energy (FE) per block chiseled. 0: it needs no power at all.").defineInRange("energyPerItem", 10, 0, 1_000_000);
        TICKS_PER_OPERATION = b.comment("Ticks between operations; each operation chisels the whole input stack (20 ticks: a second).")
                .defineInRange("ticksPerOperation", 10, 1, 1_200);
        b.pop();
        SPEC = b.build();
    }

    private ACConfig() {}

    /** A value, or {@code fallback} while the config isn't loaded. */
    public static int get(ForgeConfigSpec.IntValue value, int fallback) {
        try {
            return SPEC.isLoaded() ? value.get() : fallback;
        } catch (IllegalStateException e) {
            return fallback;
        }
    }
}
