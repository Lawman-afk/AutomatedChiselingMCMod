package dev.automatedchiseling.gametest;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import dev.automatedchiseling.AutomatedChiseling;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * How the tests {@link ACGameTests} lists reach the game on 26.3 (Culprit's way): each test's function in the vanilla
 * TEST_FUNCTION registry, and a test instance on {@link RegisterGameTestsEvent}. The developer's checks: this package
 * and the test structures are left out of the released jar, and do anything only when the run names the mod in
 * {@code neoforge.enabledGameTestNamespaces}.
 */
@EventBusSubscriber(modid = AutomatedChiseling.MODID)
public final class GameTestRegistration {
    private static final boolean ENABLED = Arrays.asList(System.getProperty("neoforge.enabledGameTestNamespaces", "").split(","))
            .contains(AutomatedChiseling.MODID);

    private GameTestRegistration() {}

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(AutomatedChiseling.MODID, path);
    }

    @SubscribeEvent
    public static void registerFunctions(RegisterEvent event) {
        if (!ENABLED) {
            return;
        }
        event.register(Registries.TEST_FUNCTION, helper -> {
            for (ACGameTests.TestSpec spec : ACGameTests.specs()) {
                Consumer<GameTestHelper> body = spec.body();
                helper.register(id(spec.name()), body);
            }
        });
    }

    @SubscribeEvent
    public static void registerTests(RegisterGameTestsEvent event) {
        if (!ENABLED) {
            return;
        }
        Map<String, Holder<TestEnvironmentDefinition<?>>> environments = new HashMap<>();
        String only = System.getProperty("automatedchiseling.onlyTests", "");
        List<String> chosen = only.isBlank() ? List.of() : Arrays.asList(only.split(","));
        for (ACGameTests.TestSpec spec : ACGameTests.specs()) {
            if (!chosen.isEmpty() && !chosen.contains(spec.name())) {
                continue;
            }
            Holder<TestEnvironmentDefinition<?>> environment = environments.computeIfAbsent("default", b -> event.registerEnvironment(id(b)));
            TestData<Holder<TestEnvironmentDefinition<?>>> data = new TestData<>(environment, Level.OVERWORLD, spec.structure(), spec.maxTicks(), 0,
                    true, Rotation.NONE, false, 1, 1, false, 0);
            ResourceKey<Consumer<GameTestHelper>> function = ResourceKey.create(Registries.TEST_FUNCTION, id(spec.name()));
            event.registerTest(id(spec.name()), new FunctionGameTestInstance(function, data));
        }
    }
}
