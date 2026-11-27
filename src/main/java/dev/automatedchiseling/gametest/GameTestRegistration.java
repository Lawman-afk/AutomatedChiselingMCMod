package dev.automatedchiseling.gametest;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import dev.automatedchiseling.AutomatedChiseling;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.neoforge.gametest.GameTestHolder;

/**
 * Main's GameTests (its {@link ACGameTests} list) as 1.21.1 runs them (this branch's own, manual.txt; Culprit's way): a
 * generator makes a test function of each, all in one batch, side by side. Dev runs only (build.gradle names the mod;
 * the jar leaves this package out).
 */
@GameTestHolder(AutomatedChiseling.MODID)
public final class GameTestRegistration {
    private GameTestRegistration() {}

    @GameTestGenerator
    public static List<TestFunction> tests() {
        // -PonlyTests=<name>,<name>: only those tests (a quicker run).
        String only = System.getProperty("automatedchiseling.onlyTests", "");
        List<String> chosen = only.isBlank() ? List.of() : Arrays.asList(only.split(","));
        List<TestFunction> out = new ArrayList<>();
        for (ACGameTests.TestSpec spec : ACGameTests.specs()) {
            if (!chosen.isEmpty() && !chosen.contains(spec.name())) {
                continue;
            }
            out.add(new TestFunction("automatedchiseling", spec.name(), spec.structure().toString(), Rotation.NONE, spec.maxTicks(), 0L,
                    true, false, 1, 1, false, spec.body()));
        }
        return out;
    }
}
