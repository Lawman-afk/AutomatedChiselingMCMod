package dev.automatedchiseling.machine;

import java.util.Locale;

import dev.automatedchiseling.AutomatedChiseling;

/** How the machine reacts to redstone (DESIGN.md §5): cycled with the button in its screen. */
public enum RedstoneMode {
    IGNORE, HIGH, LOW;

    public String translationKey() {
        return AutomatedChiseling.MODID + ".redstone_mode." + name().toLowerCase(Locale.ROOT);
    }

    public boolean allows(boolean powered) {
        return switch (this) {
            case IGNORE -> true;
            case HIGH -> powered;
            case LOW -> !powered;
        };
    }

    public RedstoneMode next() {
        return values()[(ordinal() + 1) % values().length];
    }

    public static RedstoneMode byId(int id) {
        return id >= 0 && id < values().length ? values()[id] : IGNORE;
    }
}
