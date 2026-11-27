![Automated Chiseling: three Chiseling Machines at work in a plains valley of a normally generated world, fed by hoppers, with the title and the tagline "A powered machine that automates every chisel mod."](https://raw.githubusercontent.com/Lawman-afk/AutomatedChiselingMCMod/main/docs/branding/banner.jpg)

**One powered machine that chisels whole stacks, for every chisel mod.**

Chisel mods give you hundreds of decorative blocks, but making them means clicking through a chisel's screen one stack
at a time. The **Chiseling Machine** does it for you: put the mods' chisels or workbenches in its tool row, pick the
block you want once from pictures of every variant, and feed it from a chest, a hopper, a pipe or an AE2 network. Each
stack that goes in comes out as the block you chose.

**NeoForge** for Minecraft **26.3**, **26.1.2** and **1.21.1** · **Forge** for **1.20.1**

## Pick it once

![The Chiseling Machine's screen: a stack of stone in, and every variant of stone its tools can make, waiting for a choice](https://raw.githubusercontent.com/Lawman-afk/AutomatedChiselingMCMod/main/docs/screenshots/screen_picker.jpg)

- **The tool row:** nine slots for chisels, chisel workbenches, a stonecutter or a woodcutter. Every group of blocks the
  tools cover can be made. **Tools never wear out**, whatever they do by hand.
- **The grid:** put a block in and every variant it can become is shown as a picture; click one to choose it. With the
  input empty, every group the tools cover is listed, so you can set your choices before anything arrives. Search by
  name.
- **One choice per group:** the machine remembers a choice for each group, so one machine fed stone, andesite and
  deepslate turns each into its own chosen block. Right-click a choice to clear it.
- **A whole stack at a time:** each operation chisels the whole input stack (half a second by default), into two
  output slots, so blocks that become two slabs still fit.

## A machine like the others

![The configuration tab: each face's items and energy, auto-eject, and the redstone modes](https://raw.githubusercontent.com/Lawman-afk/AutomatedChiselingMCMod/main/docs/screenshots/screen_config.jpg)

- **Energy:** an FE buffer, filled from any face you allow. 10 FE a block by default, or none at all (see the config).
- **On / Off** switch: switched off it holds what comes in, so you can change a choice first.
- **Configuration tab:** for each face, items **None**, **Input**, **Output** or **Input & Output**, and energy on or
  off; **auto-eject** pushes finished blocks out of every output face.
- **Redstone:** ignore it, run with a signal, or run without one.
- **Status light:** working, no power, no tool, no choice yet, output full, switched off.

![The workshop at dusk: the three machines' windows lit while they work](https://raw.githubusercontent.com/Lawman-afk/AutomatedChiselingMCMod/main/docs/screenshots/dusk.jpg)

## AE2 autocrafting

AE2's **pattern providers** hand their patterns straight to the machine. Encode a processing pattern (for example 64
stone into 64 stone bricks), put it in a provider facing a Chiseling Machine, and the machine makes exactly what the
pattern asks for and sends it back, whatever its own choices are. One machine serves every pattern of its provider.
Give each machine its own provider with nothing else beside it.

## Mods it works with

| | 26.3 | 26.1.2 | 1.21.1 | 1.20.1 |
|---|---|---|---|---|
| Rechiseled (and its add-ons) | ✓ | ✓ | ✓ | ✓ |
| Chisel Reborn (and Factory Blocks) | ✓ | ✓ | ✓ | ✓ |
| Chisel 3 | ✓ | ✓ | ✓ | |
| Chisel Modern | | ✓ | ✓ | ✓ |
| Chipped (any of its workbenches does every group) | | | ✓ | ✓ |
| Builder's Delight | | | ✓ | ✓ |
| Architect's Chisel | | | ✓ | ✓ |
| Vanilla stonecutter (and every mod made of stonecutter recipes) | ✓ | ✓ | ✓ | ✓ |
| Nemo's Woodcutter | ✓ | ✓ | | |
| Sawmill | | ✓ | ✓ | ✓ |
| Corail Woodcutter | | | ✓ | ✓ |
| Woodworks' sawmill | | | ✓ | ✓ |
| Applied Energistics 2 (pattern providers) | ✓ | ✓ | ✓ | ✓ |

Each is used only when it is installed; none of them is needed. Groups added by datapacks, KubeJS or add-ons to these
mods' own data come along by themselves.

## Crafting

Iron ingots in the corners, a piston at the top, a comparator either side of a stonecutter, and a block of redstone at
the bottom:

```
I P I
C S C
I R I
```

## Config

On the server (each player gets the server's values): the energy buffer (20,000 FE), the energy taken in each tick
(1,000 FE), the energy per block chiseled (10 FE; **0 means it needs no power at all**, for packs without power) and
the ticks between operations (10). The file is `config/automatedchiseling-synced.toml` on 26.3,
`config/automatedchiseling-server.toml` on 26.1.2 and 1.21.1, and `serverconfig/automatedchiseling-server.toml` in the
world's folder on 1.20.1.

## FAQ

- **Does the server need it?** Yes, on the server and on every player's game (it adds a block).
- **Will it slow my game?** No. The groups are worked out once when the world loads (and on `/reload`), never while
  machines work, and an idle machine does nothing.
- **Forge or Fabric?** NeoForge on 26.3, 26.1.2 and 1.21.1; Forge on 1.20.1. No Fabric.
- **Does it need any of the chisel mods?** No. Without any, it works with the vanilla stonecutter's recipes.
