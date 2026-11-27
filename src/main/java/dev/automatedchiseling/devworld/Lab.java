package dev.automatedchiseling.devworld;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import dev.automatedchiseling.AutomatedChiseling;
import dev.automatedchiseling.client.ChiselingMachineScreen;
import dev.automatedchiseling.machine.ChiselingMachineBlock;
import dev.automatedchiseling.machine.ChiselingMachineBlockEntity;
import dev.automatedchiseling.machine.SideConfig;
import dev.automatedchiseling.registry.ACRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.FileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.WorldDimensions;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.flat.FlatLayerInfo;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.event.TickEvent;

/**
 * Development aid, left out of the released jar (build.gradle; found by its annotation): the world the user tests in.
 * With {@code -Dautomatedchiseling.lab=true} (the {@code lab} Gradle run) the client makes a flat creative world, "Chisel
 * Lab" (run/saves/chisel_lab): a row of Chiseling Machines with signs saying what each shows (a hopper line from a chest
 * of stone through a machine into a chest; a machine with an empty input to choose ahead; the config tab), checks that
 * the line works and the screen fills its grid, photographs the screens (run/screenshots/lab_*.png) and quits, the
 * world saved to copy into the test instance's saves. The machines are given their power when the world is built (a
 * prepared world: no cheat item); the chisel mods' own rows come with their support.
 */
@EventBusSubscriber(value = Dist.CLIENT, modid = AutomatedChiseling.MODID)
public final class Lab {
    private static final boolean ENABLED = Boolean.getBoolean("automatedchiseling.lab");
    private static final int SETTLE = 200, EACH = 40;
    /** The hopper line's machine, and the machine with an empty input. */
    private static final BlockPos LINE = new BlockPos(0, 0, 6), AHEAD = new BlockPos(5, 0, 6);

    private record View(String name, Vec3 eye, float yaw, float pitch, Consumer<Minecraft> setup) {}

    private static boolean worldMade, built;
    private static int waited, shot, ground;
    private static List<View> views = List.of();
    private static final List<String> checks = new ArrayList<>();
    /** With Rechiseled: the machine at work and what it was set to make. */
    private static BlockPos rechiseledWork;
    private static net.minecraft.world.item.Item rechiseledTarget;
    /** With AE2: its corner is built (Ae2Lab), and the network's job is under way. */
    private static boolean withAe2;

    private Lab() {}

    @SubscribeEvent
    public static void tick(net.minecraftforge.event.TickEvent.ClientTickEvent event) { if (event.phase != net.minecraftforge.event.TickEvent.Phase.END) return;
        if (!ENABLED) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        mc.options.pauseOnLostFocus = false;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) {
            mc.setScreen(null);
        }
        if (mc.options.tutorialStep != net.minecraft.client.tutorial.TutorialSteps.NONE) {
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
        }
        if (mc.level == null && !worldMade && mc.screen instanceof net.minecraft.client.gui.screens.TitleScreen) {
            worldMade = true;
            try {
                var settings = new LevelSettings("Chisel Lab", GameType.CREATIVE, false, net.minecraft.world.Difficulty.NORMAL, true,
                        new net.minecraft.world.level.GameRules(), WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel(fresh(mc, "chisel_lab"), settings, new WorldOptions(0L, false, false), Lab::flat);
            } catch (IOException e) {
                AutomatedChiseling.LOGGER.error("Lab: could not make a world", e);
            }
            return;
        }
        MinecraftServer server = mc.getSingleplayerServer();
        if (mc.level == null || mc.player == null || server == null) {
            return;
        }
        mc.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
        if (!built) {
            built = true;
            server.execute(() -> build(server.overworld()));
            return;
        }
        if (withAe2) {
            server.execute(() -> Ae2Lab.tick(server.overworld()));   // sends the network's job once it is worked out
        }
        if (++waited < SETTLE) {
            return;
        }
        if (!mc.options.hideGui) {
            mc.options.hideGui = !mc.options.hideGui;
        }
        int t = ++shot;
        if (t % EACH != 0) {
            return;
        }
        int step = t / EACH;
        if (step > 1 && step - 2 < views.size()) {
            View v = views.get(step - 2);
            if (v.name().startsWith("screen") && !v.name().equals("screen_config") && !v.name().equals("screen_ahead") && ((Object) mc.screen) instanceof ChiselingMachineScreen s) {
                check(s.cellsShown() > 0, "the " + v.name() + " picture's grid shows blocks (" + s.cellsShown() + ")");
            }
            Screenshot.grab(mc.gameDirectory, "lab_" + v.name() + ".png", mc.getMainRenderTarget(),
                    msg -> AutomatedChiseling.LOGGER.info("Lab: {}", msg.getString()));
        }
        if (step - 1 < views.size()) {
            View v = views.get(step - 1);
            server.execute(() -> {
                ServerPlayer p = dev.automatedchiseling.legacy.J21.first(server.getPlayerList().getPlayers());
                p.closeContainer();
                p.teleportTo(server.overworld(), v.eye().x, v.eye().y - 1.62, v.eye().z, v.yaw(), v.pitch());
            });
            v.setup().accept(mc);
            return;
        }
        if (step - 1 == views.size()) {
            server.execute(() -> {
                ServerPlayer p = dev.automatedchiseling.legacy.J21.first(server.getPlayerList().getPlayers());
                p.closeContainer();
                finish(server.overworld());
                p.teleportTo(server.overworld(), 0.5, ground, 0.5, 0f, 10f);
            });
            return;
        }
        if (step - 1 > views.size() + 1) {
            AutomatedChiseling.LOGGER.info("Lab built");
            mc.stop();
        }
    }

    /** The checks' results in the log. */
    private static void finish(ServerLevel level) {
        int bricks = 0;
        if (((Object) level.getBlockEntity(new BlockPos(LINE.getX(), ground, LINE.getZ() + 1))) instanceof ChestBlockEntity chest) {
            for (int i = 0; i < chest.getContainerSize(); i++) {
                bricks += chest.getItem(i).is(Items.STONE_BRICKS) ? chest.getItem(i).getCount() : 0;
            }
        }
        check(bricks > 0, "the hopper line chiseled stone into stone bricks in the chest (" + bricks + ")");
        if (rechiseledWork != null) {
            int made = 0;
            if (((Object) level.getBlockEntity(rechiseledWork)) instanceof ChiselingMachineBlockEntity w && rechiseledTarget != null) {
                for (int slot : new int[] {ChiselingMachineBlockEntity.OUTPUT_A, ChiselingMachineBlockEntity.OUTPUT_B}) {
                    made += w.inventory().getItem(slot).is(rechiseledTarget) ? w.inventory().getItem(slot).getCount() : 0;
                }
            }
            check(made == 64, "Rechiseled: 64 andesite became 64 " + rechiseledTarget + " (" + made + ")");
        }
        if (withAe2) {
            long got = Ae2Lab.bricks(level);
            check(got >= 64, "AE2: the network asked for 64 stone bricks, and its pattern provider's Chiseling Machine made them (" + got + ")");
        }
        boolean ok = checks.stream().allMatch(c -> c.startsWith("PASS"));
        for (String c : checks) {
            AutomatedChiseling.LOGGER.info("Lab check: {}", c);
        }
        AutomatedChiseling.LOGGER.info("Lab checks: {} of {} passed{}", checks.stream().filter(c -> c.startsWith("PASS")).count(), checks.size(),
                ok ? "" : " (SOME FAILED)");
    }

    private static void check(boolean ok, String what) {
        checks.add((ok ? "PASS " : "FAIL ") + what);
    }

    /** On the server: the rules, the machines, the signs, then the views to take. */
    private static void build(ServerLevel level) {
        var commands = level.getServer().getCommands();
        var source = level.getServer().createCommandSourceStack().withSuppressedOutput();
        for (String c : List.of("time set 6000", "gamerule advance_time false", "gamerule advance_weather false", "weather clear",
                "gamerule spawn_mobs false", "difficulty peaceful", "kill @e[type=!player]")) {
            commands.performPrefixedCommand(source, c);
        }
        for (int cx = -2; cx <= 2; cx++) {
            for (int cz = -2; cz <= 2; cz++) {
                level.getChunk(cx, cz);
            }
        }
        ground = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, 0, 0);
        int y = ground;

        // The hopper line: a chest of stone over a hopper into the machine; the machine's output face east, auto-eject on,
        // a chest beside it to take the stone bricks.
        BlockPos line = new BlockPos(LINE.getX(), y, LINE.getZ());
        ChiselingMachineBlockEntity a = machine(level, line);
        a.choose("stonecutter:minecraft:stone", Items.STONE_BRICKS);
        a.changeSides(SideConfig::toggleAutoEject);
        set(level, line.getX(), y + 1, line.getZ(), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN));
        set(level, line.getX(), y + 2, line.getZ(), Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH));
        if (((Object) level.getBlockEntity(line.above(2))) instanceof ChestBlockEntity chest) {
            for (int i = 0; i < 9; i++) {
                chest.setItem(i, new ItemStack(Items.STONE, 64));
            }
        }
        set(level, line.getX(), y, line.getZ() + 1, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH));
        sign(level, line.getX() + 1, y, line.getZ() - 2, "Hopper line:", "stone in at the top,", "stone bricks out", "into the chest");

        // A machine with nothing in it: open it to choose variants ahead, see every group its tools open.
        BlockPos ahead = new BlockPos(AHEAD.getX(), y, AHEAD.getZ());
        ChiselingMachineBlockEntity b = machine(level, ahead);
        b.choose("stonecutter:minecraft:granite", Items.POLISHED_GRANITE);
        b.changeSides(SideConfig::toggleAutoEject);             // (its tick shows in the config tab's picture)
        sign(level, ahead.getX(), y, ahead.getZ() - 2, "Choose ahead:", "open it with the", "input empty: every", "group its tools do");

        sign(level, 0, y, 1, "Chisel Lab", "Chiseling Machines", "with a stonecutter", "in the tool row");

        // With Rechiseled: a machine with its chisel, andesite in the input, no choice yet.
        BlockPos rechiseled = new BlockPos(AHEAD.getX() + 5, y, AHEAD.getZ());
        boolean withRechiseled = net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(
                new net.minecraft.resources.ResourceLocation("rechiseled", "chisel"));
        if (withRechiseled) {
            ChiselingMachineBlockEntity r = machine(level, rechiseled);
            r.inventory().setItem(1, new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                    new net.minecraft.resources.ResourceLocation("rechiseled", "chisel"))));
            r.inventory().setItem(ChiselingMachineBlockEntity.INPUT, new ItemStack(Items.ANDESITE, 64));
            sign(level, rechiseled.getX(), y, rechiseled.getZ() - 2, "Rechiseled:", "its chisel in the", "tool row; andesite", "waits for a choice");
            // And one at work: its first andesite variant chosen, a stack of andesite in (the check in finish).
            BlockPos work = rechiseled.east(3);
            ChiselingMachineBlockEntity w = machine(level, work);
            w.inventory().setItem(1, r.inventory().getItem(1).copy());
            var groups = dev.automatedchiseling.variant.Variants.server().groupsFor(Items.ANDESITE, List.of("rechiseled"));
            if (!groups.isEmpty()) {
                var g = dev.automatedchiseling.legacy.J21.first(groups);
                rechiseledTarget = g.members().stream().filter(i -> i != Items.ANDESITE
                        && !net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(i).getPath().matches(".*(slab|stairs).*")).findFirst().orElse(null);
                if (rechiseledTarget != null) {
                    w.choose(g.key(), rechiseledTarget);
                }
            }
            w.inventory().setItem(ChiselingMachineBlockEntity.INPUT, new ItemStack(Items.ANDESITE, 64));
            rechiseledWork = work;
            sign(level, work.getX(), y, work.getZ() - 2, "Rechiseled:", "andesite chiseled", "into its first", "variant");
        }

        // With AE2: a working ME network, its pattern provider against a machine with no choices of its own.
        withAe2 = net.minecraftforge.fml.ModList.get().isLoaded("ae2");
        BlockPos ae2At = new BlockPos(0, y, 12);
        if (withAe2) {
            BlockPos at = Ae2Lab.build(level, ae2At, dev.automatedchiseling.legacy.J21.first(level.getServer().getPlayerList().getPlayers()));
            machine(level, at);
            // (seen from the north, east is on the left: the first sign the further west)
            sign(level, ae2At.getX() + 4, y, ae2At.getZ() - 2, "AE2: the terminal", "asks for stone", "bricks or slabs;", "the provider's two");
            sign(level, ae2At.getX() + 2, y, ae2At.getZ() - 2, "patterns go to the", "machine, which", "makes them and", "sends them back");
        }

        Vec3 front = new Vec3(2.5, y + 2.6, 1.5);
        List<View> list = new ArrayList<>(List.of(
                new View("machines", front, 0f, 30f, mc -> {}),
                // the line's machine at work, close, by day and by night (the block's art)
                new View("block_day", new Vec3(line.getX() + 1.4, y + 1.5, line.getZ() - 1.3), 35f, 20f, mc -> {}),
                new View("block_night", new Vec3(line.getX() + 1.4, y + 1.5, line.getZ() - 1.3), 35f, 20f, mc -> {
                    MinecraftServer s = mc.getSingleplayerServer();
                    s.execute(() -> s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), "time set midnight"));
                }),
                new View("screen_line", new Vec3(line.getX() + 0.5, y + 1.62, line.getZ() - 2.5), 0f, 25f, mc -> open(mc, line, null)),
                new View("screen_ahead", new Vec3(ahead.getX() + 0.5, y + 1.62, ahead.getZ() - 2.5), 0f, 25f, mc -> open(mc, ahead, null)),
                new View("screen_granite", new Vec3(ahead.getX() + 0.5, y + 1.62, ahead.getZ() - 2.5), 0f, 25f,
                        mc -> open(mc, ahead, new ItemStack(Items.GRANITE, 32))),
                new View("screen_config", new Vec3(ahead.getX() + 0.5, y + 1.62, ahead.getZ() - 2.5), 0f, 25f, mc -> {
                    ChiselingMachineScreen.setConfigTabOpen(true);
                    open(mc, ahead, null);
                }),
                new View("screen_off", new Vec3(line.getX() + 0.5, y + 1.62, line.getZ() - 2.5), 0f, 25f, mc -> {
                    ChiselingMachineScreen.setConfigTabOpen(false);
                    MinecraftServer s = mc.getSingleplayerServer();
                    s.execute(() -> ((ChiselingMachineBlockEntity) s.overworld().getBlockEntity(line)).setEnabled(false));
                    open(mc, line, null);
                })));
        if (withAe2) {
            // Early, so the job has the views after it to be done in.
            list.add(1, new View("ae2", new Vec3(ae2At.getX() + 2.5, y + 2.6, ae2At.getZ() - 3.5), 0f, 25f, mc -> {
                MinecraftServer s = mc.getSingleplayerServer();
                s.execute(() -> Ae2Lab.request(s.overworld()));
            }));
        }
        if (withRechiseled) {
            list.add(new View("screen_rechiseled", new Vec3(rechiseled.getX() + 0.5, y + 1.62, rechiseled.getZ() - 2.5), 0f, 25f,
                    mc -> open(mc, rechiseled, null)));
        }
        views = list;
    }

    /** A machine facing the spawn (north), a stonecutter in its tool row, its buffer full. */
    private static ChiselingMachineBlockEntity machine(ServerLevel level, BlockPos at) {
        level.setBlock(at, ACRegistry.MACHINE.get().defaultBlockState().setValue(ChiselingMachineBlock.FACING, Direction.NORTH), 3);
        ChiselingMachineBlockEntity m = (ChiselingMachineBlockEntity) level.getBlockEntity(at);
        m.inventory().setItem(0, new ItemStack(Items.STONECUTTER));
        m.energy().generate(ChiselingMachineBlockEntity.ENERGY_CAPACITY);
        return m;
    }

    /** Opens a machine's screen for the player (with {@code input} put in first, if given), as a click on it does. */
    private static void open(Minecraft mc, BlockPos at, ItemStack input) {
        MinecraftServer server = mc.getSingleplayerServer();
        server.execute(() -> {
            ServerLevel level = server.overworld();
            if (((Object) level.getBlockEntity(at)) instanceof ChiselingMachineBlockEntity m) {
                if (input != null) {
                    // (no choice for it yet: the picture shows the screen asking for one)
                    m.choose("stonecutter:" + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(input.getItem()), null);
                    m.inventory().setItem(ChiselingMachineBlockEntity.INPUT, input);
                }
                net.minecraftforge.network.NetworkHooks.openScreen((net.minecraft.server.level.ServerPlayer) dev.automatedchiseling.legacy.J21.first(server.getPlayerList().getPlayers()), m, at);
            }
        });
    }

    private static void set(ServerLevel level, int x, int y, int z, BlockState state) {
        level.setBlock(new BlockPos(x, y, z), state, 3);
    }

    /** A standing oak sign facing north (toward the spawn), four lines on its front. */
    private static void sign(ServerLevel level, int x, int y, int z, String... lines) {
        BlockPos at = new BlockPos(x, y, z);
        level.setBlock(at, Blocks.OAK_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION, 8), 3);
        if (((Object) level.getBlockEntity(at)) instanceof SignBlockEntity sign) {
            SignText text = sign.getText(true);
            for (int i = 0; i < Math.min(4, lines.length); i++) {
                text = text.setMessage(i, Component.literal(lines[i]));
            }
            sign.setText(text, true);
            sign.setChanged();
            level.sendBlockUpdated(at, sign.getBlockState(), sign.getBlockState(), 3);
        }
    }

    private static WorldDimensions flat(net.minecraft.core.RegistryAccess registries) {
        var biomes = registries.lookupOrThrow(Registries.BIOME);
        var settings = FlatLevelGeneratorSettings.getDefault(biomes, registries.lookupOrThrow(Registries.STRUCTURE_SET),
                        registries.lookupOrThrow(Registries.PLACED_FEATURE))
                .withBiomeAndLayers(List.of(new FlatLayerInfo(1, Blocks.BEDROCK), new FlatLayerInfo(20, Blocks.STONE),
                        new FlatLayerInfo(3, Blocks.DIRT), new FlatLayerInfo(1, Blocks.GRASS_BLOCK)),
                        java.util.Optional.empty(), biomes.getOrThrow(Biomes.PLAINS));
        return WorldPresets.createNormalWorldDimensions(registries).replaceOverworldGenerator(registries, new FlatLevelSource(settings));
    }

    private static String fresh(Minecraft mc, String name) throws IOException {
        Path saves = mc.getLevelSource().getBaseDir();
        if (Files.isDirectory(saves)) {
            try (var old = Files.list(saves)) {
                for (Path dir : old.filter(p -> Files.isDirectory(p) && p.getFileName().toString().startsWith(name)).toList()) {
                    try (var walk = Files.walk(dir)) {
                        walk.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
                    }
                }
            }
        }
        return FileUtil.findAvailableName(saves, name, "");
    }
}
