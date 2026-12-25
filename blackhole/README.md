# Black Hole

`/blackhole spawn [radius] [seconds] [blocks]` and `/blackhole clear` (operators only). `blocks` is off by default; when on, it tears up loose terrain. Needs Linkerseelib and Fabric API.

The hole is drawn by its own shader: light bends around it, the accretion disk is traced along the bent rays, and it glows through birth, life, collapse and burst. Drawing needs the mod on the client.

## Abandoned laboratory

An underground dungeon that generates on dry land in new chunks. Its entrance is a hatch ringed with hazard blocks.

- Find one: `/locate structure blackhole:lab`, then look 8 blocks further in both x and z. Or build one: `/blackhole lab` (operators only).
- The terminal in the main hall restarts the experiment: up to three black holes keep forming.
- The data centre lies at the end of the long corridor. Its racks can only be broken while the experiment runs. Breaking all of them closes the holes and awards the "New World" advancement and the Hole Artifact.

Creative mode has two tabs: **Laboratory: Blocks** and **Laboratory: Items**. The ten plain building blocks (four walls, two floors, grate, rusty panel, hazard, vent) also come as stairs, slabs, fences and trapdoors, made at a crafting table or a stonecutter. Trapdoors open by hand.

## 4.0: staff, incinerator, ending

- **Sanitar** (yellow suit) strikes with both fists for one heart. **Sanitar Incinerator** raises its flame gun, then sprays; the aim turns slowly, so step aside. They appear only in the laboratory and never spawn naturally.
- **Incinerator**: dropped by about three in ten burners, with whatever fuel was left. Hold use to spray; a full tank lasts 25 seconds. Use it empty, or sneak and use, to load a gas canister. A gauge in the top right shows the tank and your spare canisters.
- **Gas Canister**: two iron ingots, coal and gunpowder, or a drop from staff (about one in three). Staff never use up fuel; each burner starts with 5 to 78%.
- **Ending**: when the data centre falls, the camera climbs out to the surface and a huge black hole takes the top layer of ground within 18 blocks of the hatch. This is permanent and covers soil, grass, sand, gravel, snow and leaves, including any you placed yourself. Preview: `/blackhole finale` (operators only; it really removes the ground).
