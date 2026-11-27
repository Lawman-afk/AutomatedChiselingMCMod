# Automated Chiseling — Progress

| # | Step | State |
|---|---|---|
| 1 | The idea, the research (coverage, similar mods, every API), the name | done (2026-11-27): DESIGN.md; research in docs/research (local) |
| 2 | The project: build from Particle Muter's (NeoForge 26.3.0.118), git | done: builds; remote origin = github.com/Lawman-afk/AutomatedChiselingMCMod (public, 2026-11-27) |
| 3 | The machine framework from Ground Burst (block, block entity, menu, screen, side config, redstone, energy) | done (2026-11-27): one block, 9 tool slots, input, 2 outputs, FE, config tab, redstone, auto-eject, jobs (offerJob) |
| 4 | Variant sources: the stonecutter, Rechiseled, Chisel Reborn, Chisel 3, Chisel Modern, Chipped, Builder's Delight, Architect's Chisel, the woodcutters (Nemo's, Sawmill, Corail, Woodworks) | done, each checked by a GameTest on the versions it exists on |
| 5 | The screen, in Minecraft's own style (picker for the input's groups, search, on/off switch, config tab with redstone) | done after the user's first look; waiting for their next look |
| 6 | AE2 pattern providers (ICraftingMachine) | done on 26.3: a GameTest, and a working ME network in the Lab that makes 64 stone bricks through the machine |
| 6b | Server config (energy, speed; 0 energy for packs without power) | done |
| 7 | Art: the block model and textures, the GUI, previews to the user | GUI done; the block done (direction D, animated), seen in the Lab by day, night and with Complementary; the logo done (the machine itself, in its own pixels) |
| 8 | GameTests and the Lab, every version | done on all four; 26.3: 16 GameTests plain, +1 each with Chisel Reborn, Chisel 3, Nemo's, AE2; the Lab (chisel_lab, `labs.sh ... full`: Rechiseled, AE2, Nemo's) 7 of 7; the ports later |
| 9 | Ports: 26.1.2, 1.21.1, Forge 1.20.1 | done (2026-11-27): GameTests with every mod each version has, the Lab (plain, shaders, DH, full), each in its instance with the full Lab world; 1.20.1's release jar checked in a real Forge client |
| 10 | The user's test instances (AutomatedChiseling26.3, 26.1.2, 1.21.1, 1.20.1) | made by the user; keys set |
| 11 | Mod page, logo, release jars | done (2026-11-27): README, changelog, docs/CURSEFORGE.md, pictures from a normally generated world (devworld/Showcase), 0.1.0 jars for all four in each build/release and together in build/upload; waiting for the user's upload; the GitHub repository made and pushed |
