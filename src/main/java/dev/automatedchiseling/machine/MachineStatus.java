package dev.automatedchiseling.machine;

import java.util.Locale;

import dev.automatedchiseling.AutomatedChiseling;

/** Why the machine is (or is not) working: its status lamp and the lamp's tooltip. */
public enum MachineStatus {
    /** Nothing in the input. */
    IDLE,
    /** Chiseling the input into its chosen variant. */
    RUNNING,
    /** Working on a job a pattern provider handed it (DESIGN.md §6). */
    JOB,
    NO_POWER,
    /** No tool in the row covers the block in the input. */
    NO_TOOL,
    /** The block's group has no chosen variant yet. */
    NO_CHOICE,
    /** The block has extra data (a name, enchantments): the machine leaves it alone, as the chisel mods do. */
    SPECIAL,
    OUTPUT_FULL,
    REDSTONE,
    /** Switched off in its screen. */
    OFF;

    public String translationKey() {
        return AutomatedChiseling.MODID + ".status." + name().toLowerCase(Locale.ROOT);
    }

    /** The lamp: green working, amber waiting, red stuck. */
    public int lampColor() {
        return switch (this) {
            case RUNNING, JOB -> 0xFF4AFF6A;
            case IDLE, NO_CHOICE, OFF -> 0xFFFFB020;
            default -> 0xFFFF3A2A;
        };
    }

    public static MachineStatus byId(int id) {
        return id >= 0 && id < values().length ? values()[id] : IDLE;
    }
}
