# Automated Chiseling — Design

## 1. What it is

One powered machine, the **Chiseling Machine**, that does what the chisel mods make you do by hand:
- it takes a stack of blocks in, plus a chisel or chisel workbench from any of the chisel mods in a row of tool slots;
- it turns the **whole stack at once** into the variant the player picked from a grid of block pictures, and puts it in its
  output, where pipes, hoppers and auto-eject take it away;
- the choice is saved in the machine, so it keeps working after the screen is closed;
- an **AE2 pattern provider** beside it can ask it for any variant: each pattern says its own output, so one machine
  serves every chiseling pattern in the provider.

The user's brief (2026-11-27), condensed:
> "an input outpout machine that has a slot for a chisel/bench, and then takes an input block and has a selectable screen
> showing all the block options (as blocks not just as text) that will save the selection ... then the chiseled block is
> put in the output slot, which can be piped out ... setup like the standard machine, config tab, energy bar, a good
> example is the default for ground burst machines ... just make it fast, and do the whole imported stack at once
> (therefore there is no need for the upgrades tab), also in the configs add the standard redstone control options ...
> The significance in this mod will be its coverage".

Every chisel mod is optional. With none installed the machine still loads, says so in its screen and does nothing.

## 2. Versions and coverage

Main is NeoForge 26.3 (Java 25); ports to NeoForge 26.1.2, NeoForge 1.21.1 (Java 21) and Forge 1.20.1 (Java 17), made as
Particle Muter's and Culprit's are (`tools/backport/port.py` per branch, 1.20.1 from 1.21.1). Loader ranges are the whole
Minecraft version from its first build the mod can use (the lesson of Particle Muter 1.0.0 and Culprit 0.1.0).

| Chisel mod (package) | 26.3 | 26.1.2 | 1.21.1 | 1.20.1 | Tool items | Groups read from |
|---|---|---|---|---|---|---|
| Rechiseled (`com.supermartijn642.rechiseled`) | 1.2.6a | 1.2.6 | 1.2.6 | 1.2.6 | `rechiseled:chisel` | `ChiselingRecipeManager` (data, synced; worth: slabs 0.5) |
| Chisel Reborn (`com.periut.chisel`) | 2.2.1 | 2.2.1 | 2.0.1 | 2.0.0 | `chisel:chisel` | `ChiselGroupLookup` (built in code, 1:1) |
| Chisel Modern (`com.leclowndu93150.chisel`) | — | 1.3.4 | 1.4.1 | 1.3.3 | iron, diamond, hitech chisels | `CarvingHelper`, tags `chisel:carving/<group>` |
| Chisel 3 (`io.github.chiselteam.chisel`) | 26.3.0.2 | 26.1.2.21 | 1.21.1.3 | — | iron, diamond, obsidian chisels, any item with the chisel ability | `ChiselAPI.getFamily`, a synced datapack registry |
| Chipped (`earth.terrarium.chipped`) | — | — | 4.0.2 | 3.0.7 | its 7 workbenches; on 1.21.1 also its 6 hand tools | 1.21.1: one `chipped:workbench` type, any bench does any group; 1.20.1: 7 types, but here any Chipped bench does all of them, as on 1.21.1 |
| Builder's Delight (`buildersdelight`) | — | — | yes | yes | `buildersdelight:iron_chisel` | data `data/<ns>/chisel/<group>.json` (`{"variants":[...]}`, 100+ groups) |
| Architect's Chisel (`architectschisel`) | — | — | yes | yes | its chisel | built in code (`ChiselRecipeFactory`) |
| Vanilla stonecutter (any mod's stonecutting recipes) | yes | yes | yes | yes | `minecraft:stonecutter` | stonecutting recipes: one way, input to each result, with its count |

- Chisel Modern and Chisel 3 have Auto Chisels of their own; they are in so that one machine does every mod in a pack (the
  user: "we can add support for chisel modern just to make it all one machine"; Chisel 3 the same, found later).
- Chisel Reborn, Chisel Modern and Chisel 3 all use the mod id `chisel`, and the loader refuses two mods of one id in a pack
  ("duplicate mods"), so only one of them is ever installed: each is
  recognised by a class of its own package, never by the mod id or by the item id `chisel:chisel`.
- Chipped has no 26.x release (an unreleased 26.1 branch exists): when one comes out it is added there.
- **Coverage, the user: "I want this mod to have a VERY broad mod coverage. so maybe look at the top 5-10 (compatible)
  chisel mods of each version, and support each of them"** (survey: `docs/research/coverage_survey.md`). Through the
  readers above, these come for free:
  - Rechiseled's recipes: Rechiseled: Create's blocks, Rechiseled: Chipped, Rechiseled: Builder's Delight,
    AntiBlocksReChiseled, Rechiseled: Cobblemon;
  - Chisel Reborn's groups: Factory Blocks (it adds its group "factory" to Chisel Reborn's in code);
  - the stonecutter: Chiseleded OG, Masonry, BetterBlockZ, J.A.C.M, Lapidarist, Many Chiseled Blocks X, Chipped Express;
  - Chisel Chipped Integration and Every Compat, which add to these mods' groups.
- The top chisel-style mods per version, all covered:
  - 26.3: Rechiseled, Chisel Reborn, Factory Blocks, AntiBlocksReChiseled, Masonry, Chisel 3, Chiseleded OG (about 7 exist);
  - 26.1.2: the same plus BetterBlockZ and Chisel Modern;
  - 1.21.1: Chipped, Rechiseled, Rechiseled: Create, Chisel Reborn, Factory Blocks, AntiBlocksReChiseled, Builder's
    Delight, Masonry, Chisel 3, BetterBlockZ, Chisel Modern, J.A.C.M, Lapidarist, Architect's Chisel;
  - 1.20.1: the same without Chisel 3, plus Many Chiseled Blocks X.
- Left out: Chisels & Bits, LittleTiles (sculpting); Charming Chisels (12 fixed-pattern chisels, an MCreator mod, 11K);
  Carpentry & Chisels (15K, its patterns may be block states of one block, which items can't carry).
- **Woodcutter workstations are covered too** (the user: "The woodcutter workstations can be supported too"): Sawmill
  (MehVahdJukaar, `sawmill:woodcutting`; 26.1.2, 1.21.1, 1.20.1), Corail Woodcutter (`corail_woodcutter:woodcutting`;
  1.21.1, 1.20.1), Woodworks' Sawmill (`woodworks:sawing`; 1.21.1, 1.20.1), Nemo's Woodcutter
  (`nemos_woodcutter:woodcutting`; 26.3, 26.1.2). Their blocks go in the tool row; their recipes read like the
  stonecutter's (one way, with counts). Nothing automates these recipe types today.
- Research, with every signature and Maven coordinate: `docs/research/rechiseled_chiselreborn.md`,
  `chipped_chiselmodern.md`, `ae2_and_autocrafting.md`, `coverage_survey.md` (local).

## 3. The machine

- One block, horizontal facing, the size of a block; a static block model in Minecraft's style (no GeckoLib: no
  dependency for a utility mod), the front lit while it works (an ACTIVE block state).
- **Slots**: a row of **9 tool slots** (one inventory row wide; the most any pack needs: 1.20.1 with every covered mod); 1 input; 2 outputs (Rechiseled can turn a block into 2 slabs, so a full stack of 64
  can become 128). It converts as much of the input as the outputs have room for and leaves the rest.
- **Speed**: one operation every 10 ticks converts the whole input stack; energy per item converted (§7). No upgrades.
- **Energy**: an FE buffer, filled from any face whose energy switch is on.
- **Tools**: a slot takes only an item some installed chisel mod counts as its tool or bench. Tools are **never worn**,
  whatever the mod does by hand (the user: "Remove the tool wear please"). Chisels that carry items in them
  (Rechiseled's held stack, Chisel Reborn's bundle contents) are never changed.
- **Inputs it takes**: only blocks that are in a group some tool in the row covers, and that have a saved choice (pipes
  and hoppers can't fill it with what it can't do). Stacks with extra components (renamed, enchanted) are refused, as
  Rechiseled's own "chisel all" skips them.

## 4. Choosing the variant (the picker)

- The screen shows, right of the slots, a **grid of block pictures** (items drawn as in an inventory, 16 px, with their
  names in the tooltip), scrolled, with a search box.
- With a block in the input, the grid shows **its group**; with the input empty, a list of every group the tools cover
  (each shown by its first block), to set choices before anything arrives.
- Clicking a variant **saves it for that group**: the machine keeps one choice per group, so a machine fed andesite and
  granite turns each into its own chosen block. Saved choices show with a frame; right-click clears one.
- The groups come from the server when the screen opens (a payload): on 26.x Chipped's recipes aren't on the client, and
  one path for every mod keeps the screen the same everywhere.
- Group lists are cached on the server and rebuilt on datapack reload (Rechiseled's `onRecipesLoaded`; tags for Chisel
  Modern; Chisel 3's registry); never computed per tick.

## 5. The rest of the screen (Ground Burst's machine screen)

Copied from Ground Burst's single-block machine (its `MachineScreen`, `MachineLayout` from `tools/assets/gui.py`,
`SideConfigTab`), in this mod's own colours:
- the **energy bar** with its FE tooltip, the **progress arrow**, the **status lamp** (working, no power, no tool, no
  choice, output full, off), the **on/off switch**;
- the **config tab**: per face (relative to the front) items None / Input / Output / Input & Output, energy on or off,
  auto-eject;
- in the config tab, the **redstone modes**: Ignore redstone, Run with a signal, Run without one;
- no upgrades tab.

## 6. AE2 pattern providers (`docs/research/ae2_and_autocrafting.md`)

- The machine offers AE2's `ICraftingMachine` (an adapter in a compat package, loaded only with AE2; the block entity never
  names an AE2 class). A pattern provider tries crafting machines before anything else and hands over the pattern with
  its inputs.
- `acceptsPlans()` is always true (if it were false the provider would push raw blocks in with no pattern). A job is
  taken (`pushPattern` true) only if the machine is idle, has power, its tools cover the conversion, and the pattern is
  one input item to one output item of the same group; otherwise false, and AE2 tries elsewhere or again next tick.
- The job sits in its own buffer, apart from the input and output slots and the saved choices; the result goes back
  through the provider face (`ejectionDirection`), exactly the pattern's output and amount, retried each tick until it
  fits. The screen shows the job while it runs.
- One push is one craft: "craft 640" of a 64 → 64 pattern is 10 pushes, each done at once. Extended AE and Advanced AE's
  providers take the same path.
- Players encode ordinary processing patterns in AE2's Pattern Encoding Terminal. The mod page advises one provider per
  machine with nothing else beside it (a refused push may go to another neighbour of the provider).
- Refined Storage 2's autocrafter has no such path (it hands over items only); the per-group choices cover a
  one-machine-many-blocks setup there. Integrated Crafting has an override hook: a later add-on.

## 7. Numbers (the synced server config, `config/automatedchiseling-synced.toml`)

| Setting | Default |
|---|---|
| Energy buffer | 20,000 FE |
| Energy input per tick | 1,000 FE |
| Energy per item converted | 10 FE (640 FE a full stack); 0: no power needed at all |
| Ticks per operation | 10 (a full stack in half a second) |

## 8. Crafting the machine

From vanilla items only (no mod is required): a stonecutter at the centre, iron ingots, a piston, redstone and a
comparator in a shaped recipe; tested in a GameTest and shown in JEI where JEI is installed.

## 9. Testing

- **GameTests** for every behaviour, run with each chisel mod (`-PwithRechiseled`, `-PwithChiselReborn`,
  `-PwithChiselModern`, `-PwithChisel3`, `-PwithChipped`, `-PwithAE2`; the `chisel` mods one at a time): converts a full
  stack; slabs that don't fit stay in the input; per-group choices; refuses inputs outside the tools' groups; tools never worn; redstone modes; side config; auto-eject; AE2 jobs with two patterns of the same group on one
  machine, the CPU's job completing; no work without power.
- **The Lab** (`runLab`, devworld, out of the jar): a prepared world with machines set out for each mod, pipes, an AE2
  network with a provider and patterns, and signs saying what to try; it photographs the screens for review.
- Every version, the release jar in a real client of its loader before release.

## 10. Art

The block model, its textures and the GUI follow the art rules (vanilla numbers, ramps, previews to the user first):
a riveted dark-steel casing (the placeholder's look the user liked, made final: tools/art_block.py), a deep window on
the front with a chisel head on a piston over a stone block, vents on the sides, a grated intake on top. Working, the
window lights blue-white and the head strikes the stone (an animated texture: raised, falling, strike with sparks and a
flash, the sparks flying out, lifting; 12 ticks a loop), and the block gives light 7, about half a furnace's. Logo in the clean utility
style with the diagonal stripe (the user's signature).

## Decision log

| Date | Decision |
|---|---|
| 2026-11-27 | The mod, at the user's word (quoted in §1): a machine that automates the chisel mods that can't be automated. |
| 2026-11-27 | Name **Automated Chiseling**, the user's pick ("Automated Chiseling is Great") from names checked on CurseForge (every category) and Modrinth; it says what the mod does, as "Auto Chisel" (taken) does. Mod id `automatedchiseling`, package `dev.automatedchiseling`. |
| 2026-11-27 | Chisel Modern is covered despite its own Auto Chisel (the user: "just to make it all one machine"); Chisel 3, found in the API research, the same way. |
| 2026-11-27 | One machine, not two, for AE2 (the user asked for a view): the pattern provider hands each pattern to the machine, so one machine serves every pattern; nothing changes for players without AE2. A row of tool slots so one machine covers every mod and bench (the user: "the row sounds good too"). |
| 2026-11-27 | One choice per group, not one per machine: a machine fed several kinds of block chisels each into its own choice, which also covers storage systems that can't say what they want (Refined Storage 2). |
| 2026-11-27 | Two output slots and partial conversion, because Rechiseled's slabs are worth half a block. Redstone: Ground Burst's three modes. |
| 2026-11-27 | No tool wear at all (the user: "Remove the tool wear please"), not even for the chisels with durability. |
| 2026-11-27 | Very broad coverage, at the user's word (§2): the top chisel-style mods per version. Two more readers (Builder's Delight, Architect's Chisel) and the vanilla stonecutter as a tool, which brings in every stonecutter-based chisel mod (Chiseleded OG, Masonry and more); Factory Blocks and the Rechiseled add-ons come through the readers already planned. |
| 2026-11-27 | The woodcutter workstations are in (the user: "The woodcutter workstations can be supported too"). |
| 2026-11-27 | The tool row is 9 slots, and any one Chipped bench covers all of Chipped on 1.20.1 too (the user: "We will do your recommendation"): a pack with every covered mod needs at most 9 tools (Rechiseled, one `chisel` mod, Chipped, Builder's Delight, Architect's Chisel, the stonecutter, three woodcutters). |
| 2026-11-27 | The screen: 176 x 222 (a double chest's), Ground Burst's gunmetal with this mod's stone-blue accent (`tools/gui.py`): energy bar down the left, input, arrow, two outputs and a picture of the chosen variant along the top, the search box and a 7 x 3 grid of block pictures with a scroll bar, the 9 tool slots, the inventory. The groups reach clients in a packet (on joining, after each reload), so the picker needs none of the chisel mods' client data. Groups are "one way" for workstation recipes (the stonecutter: the input's results, with their counts) and any-to-any for chisel groups. |
| 2026-11-27 | After the user's first look: "I can't palce the chisel in the tool slot? Only the stonecutter" (the chisel mods' readers weren't in yet: Rechiseled's added first, it is the user's 26.3 instance's); "remove the preview output on the right side"; "have the search section will all the possible inputs, prior to placing in an input is confusing" (the grid now shows only the input's groups, and asks for a block when the input is empty); "we need like an on and off switch in the GUI, and move redstone UI into the config panel" (an on/off button by the outputs: off, it holds its input and takes no jobs, so a choice can be changed first; the three redstone modes are buttons in the config tab); "I did not mean copy it's look and style of their GUI ... this GUI looks terrible" (redrawn in Minecraft's own container style: light grey, bevelled slots, stonecutter-like tiles, the chosen one pressed with a green edge). |
| 2026-11-27 | Rechiseled loads no recipes in the GameTest server, so its check runs in the Lab (a real game): 64 andesite into 64 of its first variant. |
| 2026-11-27 | The user's second look: "please move the status light to the top left, and shift the name over" (done); the switch, redstone icons, energy bar, chest, bolt, wrench, tool-slot chisel, check mark and config faces "all look like shit": now the redstone modes are the game's own items (gunpowder: ignore; dust: with a signal; the torch, an inverter: without), the item channel a chest, the checkbox and buttons vanilla's own sprites, the scroll bar the stonecutter's, the config faces the machine's own block textures, the tool slots a #555555 chisel silhouette as vanilla's empty-slot icons, and the power sign, wrench, bolt and energy rod redrawn as outlined item-style icons (tools/gui.py). "As items are fed ... the selection sections flashes on and off": the grid keeps the last input's variants until the screen closes, which also lets a choice be changed between stacks. |
| 2026-11-27 | The user's third look, all done: the lamp over the energy bar's middle and the title moved to x 26 (in line with the slots and the grid), its white pixel gone; the energy bar's bottom and the scroll bar's top and bottom in line with the grid's frame; the scroll thumb a pixel wider than its track on each side, the track 2 px further right; square 18 px tiles (the inventory's size), 7 to a row; a smaller power sign, drawn by hand; the wrench and bolt redrawn; the check mark longer, its long stroke to the top right (drawn over vanilla's empty checkbox); the torch raised to the button's middle; the config tab 12 px wider and its channel buttons wider; no bolts on the energy faces; the tool slots' chisel fainter and drawn only in empty slots. |
| 2026-11-27 | The user's fourth look: the channel buttons just past "Energy" (44 px) and the tab back to 118 px; the lamp on the title's centre line, shaded from a lighter middle to a darker rim instead of a white glint; "Configuration" clear of the wrench, the wrench in the same place on the open tab as the closed; a bigger chest. The power sign and wrench, after "you might have to research this": small icons read best as clean 1 px strokes on true 45 degree steps (as the check mark the user liked), so the power sign is now a thin 1 px circle and bar, and the wrench is built on a 45 degree axis, its 2 px handle in line with an open jaw on a bigger head, the jaw left clear of the outline so it reads as a gap. |
| 2026-11-27 | The user's fifth look: the check mark a pixel lower, the scroll bar a pixel left. The power sign and wrench, researched (photonstorm's 16x16 tutorial, lospec on outlines): silhouette first, chunky strokes (1 px lines vanish at this size), the outline a darker shade of the fill and only round the outside, few tones and no single-pixel shading noise. So the power sign is a 2 px ring and bar in 16 x 16 with a dark-green (dark-red) outline that stays out of the gap round the bar; the wrench a round head and a 3 px handle on one 45 degree line, the jaw a 3 px slot along it, the handle in three clean diagonal bands, outlined in a darker steel. |
| 2026-11-27 | The power button's middle on the grid frame's right edge (the user: "I meant right side"). For the icons the user asked for "a large list of options ... shown in their power slot" (tools/icon_options.py draws them where they sit): the config tab takes the gear ("Gear option is good"); the switch's first 13 options were all turned down, a second batch in white (on) and grey (off) is out for the pick. |
| 2026-11-27 | The switch: the white power sign with vanilla's text shadow, grey when off (the user's pick from the second batch, then "the vertical dash ... a little too long", "a slightly less strong white", "move the icon 1 pixel up": a 6 px bar, vanilla's button-text white #E0E0E0, a pixel higher); the chosen tile without its inner shadow. |
| 2026-11-27 | On 26.3 (the user: "Please continue with the mod now"): Chisel Reborn (65 groups, from its code; members kept to blocks) and Chisel 3 (359 families from its API and datapack registry; any item with its chisel ability is a tool; it needs its CTM Lib to run) support; the woodcutters as RecipeTypeSource entries (Nemo's on 26.3: a woodcutter block per wood, recipes with an input count, so a conversion takes whole lots: 16 oak logs make 64 planks); AE2: the machine is an ICraftingMachine through a compat adapter kept on the block entity as an Object, acceptsPlans always true, a job refused by pushPattern returning false; checked by a GameTest that pushes two patterns of one block (stone into bricks, stone into slabs) to one machine. Sawmill, Corail Woodcutter and Woodworks are entries too, checked on the versions they exist on. |
| 2026-11-27 | The Lab's AE2 corner (Ae2Lab, devworld): a creative energy cell, a controller with a 1k crafting CPU on it, a cable with a crafting terminal and a storage bus onto a chest of stone, a pattern provider with two processing patterns, a Chiseling Machine against it with no choices of its own. The Lab asks the network for 64 stone bricks (AE2's planner works only for a requester with a node on the network: the controller's) and checks they come back into storage: they do. The server config: energy buffer, input, energy per block (0: no power needed, for packs without power), ticks per operation; the screen's arrow follows the server's ticks through the menu. |
| 2026-11-27 | The block: the user turned down three workstation-like concepts ("they all look like workstations/tables rather than a machine") for the earlier steel placeholder's look; of four machines grown from it, direction D (steel, a window and a piston chisel), with a working animation; the chisel's collar drawn no wider than its rod (the user: "those side pixels removed"), and no grey chips in the frame after the strike (they "look weird"): sparks only. Light 7 while it works, so the lit window reads at night. |
| 2026-11-27 | Logo, round one, made as Culprit's and Particle Muter's (`tools/branding/logos.py`, `style.py`): a white symbol on Culprit's slate, the dashed tape in the mod's colours (the sparks' cream to the lit window's blues). Eight examples round a wide-bladed chisel: cube, cube line, carved, gear, cycle, window, variants, spark. Waiting for the user's pick. |
| 2026-11-27 | The logo's blues were too close to Particle Muter's (the user: "The colouring is too similiar to particle muter"); Culprit is yellow to magenta. Six other scales tried on three symbols (`tools/branding/palettes.py`): verdigris, moss, brass, terracotta, emerald, stone. Waiting for the user's pick of colours and symbol. |
| 2026-11-27 | Terracotta is the logo's colours (the user: "The terracota colouring is great, I would like to see more options though please"): round two, the eight first symbols in terracotta and six more (mallet, bricks, shapes, badge, faces, before after). Waiting for the user's pick. |
| 2026-11-27 | The user asked whether the logo should show the machine itself. Four examples of it (`logos.py --only ... --sheet machine_sheet`): the block as the game draws it (its own textures, the strike frame), the machine redrawn flat in steel, the same in white, its front face on; beside "bricks" and "cube" to compare. |
| 2026-11-27 | The logo: "machine pixel", the user's pick ("machine pixel looks great ... that style is more for the utilities mods, whereas something like this and ground burst are better showing something real"): the block as the game draws it (its own textures, the front on the strike frame) on the slate, the dashed tape in terracotta. In docs/branding (logo 400, icon 512) and the jar (`automatedchiseling_logo.png` 128 as logoFile, `automatedchiseling_icon.png` 64 as iconFile). Then, the user's final word: "pixel terracota glow is the best one": a soft terracotta glow behind the block, as Ground Burst's missile has its green one. |
| 2026-11-27 | The newer readers live on main and read tags and data alone, so every version has the same code and none is compiled against: Chisel Modern (item tags `chisel:carving/*`, its chisels by name or its IChiselItem), Chipped (item tags `chipped:*`; any bench or hand tool does every group, 1.20.1 too), Builder's Delight and Architect's Chisel (one source, `chiseldata`: both read every `data/<ns>/chisel/*.json` "variants" file, so either chisel does every group). Nemo's 26.1.2 has one woodcutter block, matched too. |
| 2026-11-27 | The 26.1.2 port (`Automated Chiseling 26.1.2`, port.py as Particle Muter's: SYNCED is SERVER there, blocks give a codec, test data has no dimension, signs by flag; DevRuns GLFW, by hand). GameTests pass plain and with Chisel Reborn, Chisel 3, Chisel Modern, Nemo's, Sawmill, AE2; the Lab plain, full, Iris and DH. In the user's instance with the full Lab world. |
| 2026-11-27 | The 1.21.1 port (`Automated Chiseling 1.21.1`): Ground Burst's 1.21.1 port.py and its stand-ins for 26.x's classes (dev.automatedchiseling.port: the transfer API over 1.21.1's handlers, ValueInput/Output, GuiGraphicsExtractor), its capability bridge registered; 1.21.1's recipes (getIngredients, getItems, assemble with registries), registerBlock with properties, tags as pairs; GameTests by 1.21.1's generator (by hand). The stand-in's insertStacking now opens its own transaction when given none, as NeoForge 26's does (two tests found it). GameTests pass plain and with each of Chisel Reborn, Chisel 3 (CTM Lib 1.21.1.2), Chisel Modern, Chipped, Builder's Delight, Architect's Chisel, Sawmill, Corail, Woodworks, Rechiseled, AE2. |
| 2026-11-27 | The 1.20.1 port (`Automated Chiseling 1.20.1`, Forge 47.4.28, Java 17, ModDevGradle legacy, reobfJar): from the 1.21.1 branch by Ground Burst's 1.20.1 port.py and its Forge stand-ins (dev.automatedchiseling.legacy; Ground Burst's own pieces taken out), its fixes for the 1.21.1 build's stand-ins carried over. Its own: the mod made with no arguments and its client half started by it; AE2 15 through its Forge capability (AttachCapabilitiesEvent), pattern outputs as arrays, keys' tags; the data-pack sync's player; 1.20.1's test functions; vanilla's GUI sprites drawn from 1.20.1's widgets.png, checkbox.png and the stonecutter's scroller (legacy/client/LegacySprites: the screen showed missing textures without). GameTests pass plain and with each 1.20.1 mod (Chisel Reborn, Chisel Modern, Chipped, Builder's Delight, Architect's Chisel, Sawmill, Corail, Woodworks, Rechiseled, AE2); the Lab plain, Oculus, DH, full; the release jar in a real Forge client with the instance's mods (no errors, no mixin warnings). The 1.21.1 branch lost the 55 stand-ins this mod never used. |

| 2026-11-27 | The loader ranges are the whole Minecraft version (the lesson of Particle Muter 1.0.0 and Culprit 0.1.0): [26.3,), [26.1.2,), [21.1,), Forge [47,). Checked on the oldest stable builds, as Culprit was (`-Pneo_version`/`-Pforge_version`): 26.3.0.76, 26.1.2.71, 21.1.1 and 21.1.250 (All the Mods 10's), Forge 47.1.0: every GameTest passes and the Lab 4 of 4, no loading errors. 21.1.1 works here (unlike Culprit, no MixinExtras 0.4 feature is used). |
| 2026-11-27 | Ready for upload (the user: "prepare for uploading please"): version 0.1.0 on all four; the page's pictures by devworld/Showcase in a normally generated world (seed 20261127, the nearest open level grass to the spawn: a plains valley): the workshop of three machines by day, a close-up, the picker with stone waiting for a choice, the configuration tab, the workshop at dusk with two lanterns; README and docs/CURSEFORGE.md (Markdown, a table of mods per version, images by the GitHub repository's raw URLs, which need the repository); release jars checked (versions, ranges, no dev classes or test structures: 1.20.1 calls the folder "structures", now left out too; no AI mentions; 1.20.1's mixin configs and refmap) and 1.20.1's in a real Forge client; everything gathered in build/upload. |

| 2026-11-27 | The CurseForge summary, the user's pick: "A powered machine that automates Rechiseled, Chipped, Chisel Reborn and the other chisel mods." (they turned down one naming stacks and feeding: "it doesnt need to specify the stacks, or how to feed it"). |
| 2026-11-27 | The GitHub repository, at the user's word ("Yes, make it"): https://github.com/Lawman-afk/AutomatedChiselingMCMod, public, made through the built-in browser (the user signed in), its description the CurseForge summary; main and the three port branches pushed; the page's four pictures load from its raw URLs. Before pushing: no local notes or AI mentions on any branch, every commit by Lawman-afk, labs.sh's Java path under $HOME instead of the user's folder. |
| 2026-11-27 | The banner made the usual way (the user: "what happened to the banner we normally make with it?"): `tools/branding/banner.py`, Particle Muter's: the showcase's workshop picture with the title in the terracotta scale, the stripe and the tagline "A powered machine that automates every chisel mod." No gallery for now (the user). |
