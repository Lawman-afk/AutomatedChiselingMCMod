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
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.FileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Development aid, main only, left out of the released jar: the mod page's pictures, from a normally generated world
 * (the user's rule for every picture players see). With {@code -Dautomatedchiseling.showcase=true} (the {@code showcase}
 * Gradle run) the client makes a default world from a fixed seed and, on the ground by the spawn, sets out a small
 * workshop on the nearest open, level grass: three Chiseling Machines in a row, each fed by a chest and hopper above it and putting out into a chest
 * behind it (stone into stone bricks, andesite into polished andesite, cobbled deepslate into deepslate tiles), a fourth
 * with stone in it waiting for a choice, and a low wall of what they make beside them. It photographs the workshop by day, a machine close up at work, the machine's
 * screen with every variant of stone its tools open, the configuration tab, and the workshop at dusk with the machines
 * lit. Pictures in run/screenshots/showcase_*.png, then it quits. {@code -Pseed=<n>} picks another world,
 * {@code -PshotSize=1920x1080} the page's size; run it with -PwithRechiseled -PwithChiselReborn for more variants.
 */
@EventBusSubscriber(value = Dist.CLIENT, modid = AutomatedChiseling.MODID)
public final class Showcase {
    private static final boolean ENABLED = Boolean.getBoolean("automatedchiseling.showcase");
    private static final long SEED = Long.getLong("automatedchiseling.seed", 20261127L);
    /** Ticks for the place's chunks to be made and drawn; between one view's setup and its picture. */
    private static final int SETTLE = 400, EACH = 60;

    private record View(String name, Vec3 eye, float yaw, float pitch, Consumer<Minecraft> setup) {}

    private static boolean worldMade, built;
    private static volatile List<View> views;
    private static int waited, shot;
    private static BlockPos base;

    private Showcase() {}

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!ENABLED) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        mc.options.pauseOnLostFocus = false;
        if (mc.gui.screen() instanceof net.minecraft.client.gui.screens.PauseScreen) {
            mc.gui.setScreen(null);
        }
        if (mc.options.tutorialStep != net.minecraft.client.tutorial.TutorialSteps.NONE) {
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
        }
        if (mc.level == null && !worldMade && mc.gui.screen() instanceof net.minecraft.client.gui.screens.TitleScreen) {
            worldMade = true;
            try {
                var settings = new LevelSettings("Automated Chiseling Showcase", GameType.CREATIVE, LevelSettings.DifficultySettings.DEFAULT, true,
                        WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel(fresh(mc, "automatedchiseling_showcase"), settings, new WorldOptions(SEED, true, false),
                        WorldPresets::createNormalWorldDimensions, mc.gui.screen());
            } catch (IOException e) {
                AutomatedChiseling.LOGGER.error("Showcase: could not make a world", e);
            }
            return;
        }
        MinecraftServer server = mc.getSingleplayerServer();
        if (mc.level == null || mc.player == null || server == null) {
            return;
        }
        if (!built) {
            built = true;
            mc.options.renderDistance().set(12);
            mc.options.cloudStatus().set(net.minecraft.client.CloudStatus.FANCY);
            server.execute(() -> build(server.overworld()));
            return;
        }
        if (views == null || ++waited < SETTLE) {
            return;
        }
        if (!mc.gui.hud.isHidden()) {
            mc.gui.hud.toggle();                                     // no hand or hotbar in the pictures
        }
        int t = ++shot;
        if (t % EACH != 0) {
            return;
        }
        int step = t / EACH;
        if (step > 1 && step - 2 < views.size()) {
            View v = views.get(step - 2);
            Screenshot.grab(mc.gameDirectory, "showcase_" + v.name() + ".png", mc.gameRenderer.mainRenderTarget(), 1,
                    msg -> AutomatedChiseling.LOGGER.info("Showcase: {}", msg.getString()));
        }
        if (step - 1 < views.size()) {
            View v = views.get(step - 1);
            server.execute(() -> {
                ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
                p.closeContainer();
                p.teleportTo(server.overworld(), v.eye().x, v.eye().y - 1.62, v.eye().z, Set.of(), v.yaw(), v.pitch(), true);
            });
            if (mc.gui.screen() != null) {
                mc.gui.setScreen(null);
            }
            v.setup().accept(mc);
        } else if (step - 1 > views.size() + 1) {
            AutomatedChiseling.LOGGER.info("Showcase done");
            mc.stop();
        }
    }

    /** On the server: a still day, the workshop by the spawn, the views. */
    private static void build(ServerLevel level) {
        var commands = level.getServer().getCommands();
        var source = level.getServer().createCommandSourceStack().withSuppressedOutput();
        for (String c : List.of("time set 2500", "gamerule advance_time false", "gamerule advance_weather false", "weather clear",
                "gamerule spawn_mobs false", "difficulty peaceful", "clear @a")) {
            commands.performPrefixedCommand(source, c);
        }
        BlockPos spawn = level.getRespawnData().pos();
        for (int cx = -3; cx <= 3; cx++) {
            for (int cz = -3; cz <= 3; cz++) {
                level.getChunk((spawn.getX() >> 4) + cx, (spawn.getZ() >> 4) + cz);
            }
        }
        // The ground: the nearest open, level grass to the spawn (no trees or water over it, the camera's side open too);
        // the workshop's floor levelled to it, the air above it cleared.
        base = site(level, spawn);
        int y = base.getY();
        AutomatedChiseling.LOGGER.info("Showcase: the workshop at {} in {}", base, level.getBiome(base).getRegisteredName());
        for (int dx = -2; dx <= 9; dx++) {
            for (int dz = -1; dz <= 4; dz++) {
                for (int dy = -3; dy < 0; dy++) {
                    BlockPos p = base.offset(dx, dy, dz);
                    if (level.getBlockState(p).isAir() || !level.getFluidState(p).isEmpty() || level.getBlockState(p).canBeReplaced()) {
                        level.setBlock(p, dy == -1 ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.DIRT.defaultBlockState(), 3);
                    }
                }
                level.setBlock(base.offset(dx, -1, dz), Blocks.GRASS_BLOCK.defaultBlockState(), 3);
                for (int dy = 0; dy < 8; dy++) {
                    level.setBlock(base.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }

        // Grass and flowers between the camera and the workshop cut away (only the plants: the ground is left as made).
        for (int dx = -4; dx <= 13; dx++) {
            for (int dz = -11; dz <= -2; dz++) {
                for (int dy = 0; dy < 3; dy++) {
                    BlockPos p = base.offset(dx, dy, dz);
                    if (level.getBlockState(p).canBeReplaced() && level.getFluidState(p).isEmpty()) {
                        level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
                    }
                }
            }
        }

        // The line: three machines, each with a chest and a hopper over it and a chest behind it to put out into.
        record Line(Item in, String group, Item out) {}
        List<Line> lines = List.of(new Line(Items.STONE, "stonecutter:minecraft:stone", Items.STONE_BRICKS),
                new Line(Items.ANDESITE, "stonecutter:minecraft:andesite", Items.POLISHED_ANDESITE),
                new Line(Items.COBBLED_DEEPSLATE, "stonecutter:minecraft:cobbled_deepslate", Items.DEEPSLATE_TILES));
        List<BlockPos> machines = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            Line l = lines.get(i);
            BlockPos at = base.offset(i * 3, 0, 0);
            ChiselingMachineBlockEntity m = machine(level, at);
            m.choose(l.group(), l.out());
            m.changeSides(SideConfig::toggleAutoEject);
            level.setBlock(at.above(), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN), 3);
            level.setBlock(at.above(2), Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH), 3);
            if (level.getBlockEntity(at.above(2)) instanceof ChestBlockEntity chest) {
                for (int s = 0; s < 27; s++) {
                    chest.setItem(s, new ItemStack(l.in(), 64));
                }
            }
            level.setBlock(at.south(), Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH), 3);
            machines.add(at);
        }
        // The first machine also has the chisel mods' tools in its row (when they are in the run): its screen shows them all.
        ChiselingMachineBlockEntity first = (ChiselingMachineBlockEntity) level.getBlockEntity(machines.getFirst());
        int slot = 1;
        for (String id : List.of("rechiseled:chisel", "chisel:chisel")) {
            Item tool = BuiltInRegistries.ITEM.getValue(Identifier.parse(id));
            if (tool != Items.AIR) {
                first.inventory().setItem(slot++, new ItemStack(tool));
            }
        }
        // A fourth machine to the side, as a player meets it: the tools in, a stack of stone in, no choice yet (its screen
        // shows every variant of stone to choose from).
        BlockPos fresh = base.offset(12, 0, -9);                    // (behind the wide view's camera)
        level.setBlock(fresh.below(), Blocks.GRASS_BLOCK.defaultBlockState(), 3);
        for (int dy = 0; dy < 3; dy++) {
            level.setBlock(fresh.above(dy), Blocks.AIR.defaultBlockState(), 3);
        }
        ChiselingMachineBlockEntity f = machine(level, fresh);
        for (int i = 1; i < slot; i++) {
            f.inventory().setItem(i, first.inventory().getItem(i).copy());
        }
        f.inventory().setItem(ChiselingMachineBlockEntity.INPUT, new ItemStack(Items.STONE, 64));
        // What they make, built into a low wall beside them.
        Block[] wall = {Blocks.STONE_BRICKS, Blocks.CHISELED_STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.POLISHED_ANDESITE,
                Blocks.POLISHED_ANDESITE, Blocks.DEEPSLATE_TILES, Blocks.CHISELED_DEEPSLATE, Blocks.DEEPSLATE_TILES};
        for (int i = 0; i < wall.length; i++) {
            level.setBlock(base.offset(-1 + i, 0, 3), wall[i].defaultBlockState(), 3);
            level.setBlock(base.offset(-1 + i, 1, 3), (i % 2 == 0 ? Blocks.STONE_BRICK_WALL : Blocks.DEEPSLATE_TILE_WALL).defaultBlockState(), 3);
        }
        // Two lanterns on the wall, for the evening picture.
        level.setBlock(base.offset(0, 2, 3), Blocks.LANTERN.defaultBlockState(), 3);
        level.setBlock(base.offset(6, 2, 3), Blocks.LANTERN.defaultBlockState(), 3);

        BlockPos m0 = machines.getFirst();
        Vec3 wide = new Vec3(base.getX() + 4.0, y + 3.1, base.getZ() - 8.0);
        views = List.of(
                new View("workshop", wide, 6f, 10f, mc -> {}),
                new View("close", new Vec3(m0.getX() + 2.2, y + 1.7, m0.getZ() - 1.9), 40f, 18f, mc -> {}),
                new View("screen_picker", new Vec3(fresh.getX() + 0.5, y + 1.62, fresh.getZ() - 2.5), 0f, 25f, mc -> open(mc, fresh)),
                new View("screen_config", new Vec3(m0.getX() + 0.5, y + 1.62, m0.getZ() - 2.5), 0f, 25f, mc -> {
                    ChiselingMachineScreen.setConfigTabOpen(true);
                    open(mc, m0);
                }),
                new View("dusk", new Vec3(base.getX() + 4.0, y + 2.6, base.getZ() - 6.0), 6f, 9f, mc -> {
                    ChiselingMachineScreen.setConfigTabOpen(false);
                    MinecraftServer s = mc.getSingleplayerServer();
                    s.execute(() -> s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), "time set 12900"));
                }));
    }

    /** The nearest place to {@code spawn} (searched outward) whose ground over 18 x 18 blocks is grass at one height
     * (give or take one), with no leaves or water on it: the workshop and the camera's ground. */
    private static BlockPos site(ServerLevel level, BlockPos spawn) {
        for (int r = 0; r <= 320; r += 8) {
            for (int dx = -r; dx <= r; dx += 8) {
                for (int dz = -r; dz <= r; dz += 8) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
                        continue;
                    }
                    BlockPos c = spawn.offset(dx, 0, dz);
                    level.getChunk(c.getX() >> 4, c.getZ() >> 4);
                    int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING, c.getX(), c.getZ());
                    boolean ok = true;
                    for (int x = -4; x <= 13 && ok; x += 1) {
                        for (int z = -12; z <= 5 && ok; z += 1) {
                            int px = c.getX() + x, pz = c.getZ() + z;
                            level.getChunk(px >> 4, pz >> 4);
                            int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, px, pz);
                            int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, px, pz);
                            BlockPos under = new BlockPos(px, top - 1, pz);
                            ok = top == ground && Math.abs(top - h) <= 1 && level.getBlockState(under).is(Blocks.GRASS_BLOCK);
                        }
                    }
                    if (ok) {
                        return new BlockPos(c.getX(), h, c.getZ());
                    }
                }
            }
        }
        AutomatedChiseling.LOGGER.warn("Showcase: no open level grass near the spawn; the spawn itself");
        return new BlockPos(spawn.getX(), level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, spawn.getX(), spawn.getZ()), spawn.getZ());
    }

    /** A machine facing north, a stonecutter in its tool row, its buffer full. */
    private static ChiselingMachineBlockEntity machine(ServerLevel level, BlockPos at) {
        level.setBlock(at, ACRegistry.MACHINE.get().defaultBlockState().setValue(ChiselingMachineBlock.FACING, Direction.NORTH), 3);
        ChiselingMachineBlockEntity m = (ChiselingMachineBlockEntity) level.getBlockEntity(at);
        m.inventory().setItem(0, new ItemStack(Items.STONECUTTER));
        m.energy().generate(ChiselingMachineBlockEntity.ENERGY_CAPACITY);
        return m;
    }

    /** Opens a machine's screen for the player, as a click on it does. */
    private static void open(Minecraft mc, BlockPos at) {
        MinecraftServer server = mc.getSingleplayerServer();
        server.execute(() -> {
            if (server.overworld().getBlockEntity(at) instanceof ChiselingMachineBlockEntity m) {
                server.getPlayerList().getPlayers().getFirst().openMenu(m, at);
            }
        });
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
