# Black Hole

`/blackhole spawn [radius] [seconds] [blocks]` and `/blackhole clear` (operators only). `blocks` is off by default; when on, it tears up loose terrain. Needs Linkerseelib and Fabric API.

The hole is drawn by its own shader: light bends around it, the accretion disk is traced along the bent rays, and it glows through birth, life, collapse and burst. Drawing needs the mod on the client.

## Abandoned laboratory

An underground dungeon that generates on dry land in new chunks. Its entrance is a hatch ringed with hazard blocks.

- Find one: `/locate structure blackhole:lab`, then look 8 blocks further in both x and z. Or build one: `/blackhole lab` (operators only).
- The terminal in the main hall restarts the experiment: up to three black holes keep forming.
- The data centre lies at the end of the long corridor. Its racks can only be broken while the experiment runs. Breaking all of them closes the holes and awards the "New World" advancement and the Hole Artifact.

## 4.0: staff, incinerator, ending

- **Sanitar** (yellow suit) strikes with both fists for one heart. **Sanitar Incinerator** raises its flame gun, then sprays; the aim turns slowly, so step aside. They appear only in the laboratory and never spawn naturally.
- **Incinerator**: dropped by about three in ten burners. Hold use to spray.
- **Ending**: when the data centre falls, the camera climbs out to the surface and a huge black hole takes the top layer of ground within 18 blocks of the hatch. This is permanent and covers soil, grass, sand, gravel, snow and leaves, including any you placed yourself. Preview: `/blackhole finale` (operators only; it really removes the ground).
