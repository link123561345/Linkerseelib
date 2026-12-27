# Black Hole

`/blackhole spawn [radius] [seconds] [blocks]` and `/blackhole clear` (operators only). `blocks` is off by default; when on, it tears up loose terrain. Needs Linkerseelib and Fabric API.

The hole is drawn by its own shader: light bends around it, the accretion disk is traced along the bent rays, and it glows through birth, life, collapse and burst. Drawing needs the mod on the client.

## Abandoned laboratory

A large two-floor underground complex (up to about 170 blocks across) that generates on dry land in new chunks. Its entrance is a hatch ringed with hazard blocks. Rooms are put together at random: guard post, quarters, canteen, showers, archive, containment, medbay, reactor, storage, greenhouse, office, collapsed and flooded sections.

It comes in three kinds: **sealed** (clean and guarded), **burnt** (soot, broken lamps, armed staff) and **consumed** (walls turned into anomaly stone).

- Find one: `/locate structure blackhole:lab`, then look 8 blocks further in both x and z. Or build one: `/blackhole lab [floor] [sealed|burnt|consumed]` (operators only).
- The terminal in the main hall restarts the experiment. Small black holes then form, two at a time, only above singularity emitters (main hall, containment, reactor).
- The data centre is split into two to four halls on the lower floor, reached by stairs. Racks can only be broken while the experiment runs; the terminal message shows how many are left and where the nearest one is. Breaking all of them closes the holes and awards the "New World" advancement and the Hole Artifact.

### Story and survival (7.0)

- **Doors.** Sealed bulkheads cannot be broken. Stairs down need the blue card (guard post). The data halls need, in order, the red card, a code, the yellow card (archive, lower floor) and a second code. Codes are in the scientists' notes and differ between laboratories.
- **Head Scientist.** Wakes when the terminal starts. Puts the lamps out, steps to your side or drags you to him. Always drops the red card, his goggles (night vision while worn, never wear out) and two mysterious stones.
- **Radiation.** Rises near holes and in the critical phase. Above 40% the screen breaks up and there is whispering, above 70% you weaken, at 100% you take damage. The hazmat suit stops it; decontamination pads (entrance, medbay) wash it off; a deactivator removes it at once (shapeless: mysterious stone, glass bottle, redstone). Mysterious stone sometimes drops from anomaly stone and lies in chests.
- **Notes and audio logs.** Right-click to read or play.
- **Alarm.** Ten minutes after the start comes the critical phase: more holes and rising radiation everywhere.

Key cards lie in one chest each. Walls can still be mined, so the doors can be dug around.

Creative mode has two tabs: **Laboratory: Blocks** and **Laboratory: Items**. The sixteen plain building blocks (walls, floors, tile, concrete, scorched blocks, reactor casing, anomaly stone, grate and more) also come as stairs, slabs, fences and trapdoors, made at a crafting table or a stonecutter. Trapdoors open by hand.

## 4.0: staff, incinerator, ending

- **Sanitar** (yellow suit) strikes with both fists for one heart. **Sanitar Incinerator** raises its flame gun, then sprays; the aim turns slowly, so step aside. They appear only in the laboratory and never spawn naturally.
- **Incinerator**: dropped by about three in ten burners, with whatever fuel was left. Hold use to spray; a full tank lasts 25 seconds. Use it empty, or sneak and use, to load a gas canister. A gauge in the top right shows the tank and your spare canisters.
- **Gas Canister**: two iron ingots, coal and gunpowder, or a drop from staff (about one in three). Staff never use up fuel; each burner starts with 5 to 78%.
- **Ending**: when the last data hall falls, the camera climbs out to the surface and a huge black hole takes the top layer of ground within 18 blocks of the hatch. This is permanent and covers soil, grass, sand, gravel, snow and leaves, including any you placed yourself. It plays for players within 500 blocks of the last server to fall. Those more than 96 blocks from the hatch see the camera rise over their own head and the hole open in the laboratory's direction. Preview: `/blackhole finale` (operators only; it really removes the ground).

## Horizon gear (7.5)

- Armour, blade and pickaxe, made at a smithing table: mystery stone (template), the diamond piece, horizon shard. Enchantments carry over; horizon shards repair them.
- Full armour set: holes cannot pull the wearer, no radiation, no fall damage.
- Blade: a blow drags nearby monsters to the one struck. Pickaxe: draws drops to its holder; crouch to stop.
- Hole Artifact: a magnet in the off hand, no fall damage in either hand, look straight up and use to go home (5 min cooldown). Its thrown holes sometimes bring out an Echo, so shards never run out.

## The other side (7.4)

- **Echo**: something that answers from a hole during the experiment. It moves and strikes only while no player is looking at it. It leaves a horizon shard.
- **Geiger counter**: held in either hand it clicks, shows a reading and points to the nearest hole or echo. Found beside the hazard suit, or crafted: iron ingot, copper ingot, redstone, glass pane.
- **Singularity grenade**: horizon shard, iron ingot, gunpowder, redstone. Opens a small hole for five seconds; it does not break blocks.
- **Hole Artifact**: use to throw a singularity (30 s cooldown); crouch and use to push away everything within 6 blocks.

## Polish (7.3)

Ukrainian (`uk_ua`) throughout; repainted textures (the flowers are the author's own and untouched); moving screens, server lights, emitter, reactor, wash pad, tanks and locks; new poses for the staff and the head scientist; small movements for things held in the hand; dropped items are no longer destroyed by holes.

## Living with other mods (7.2)

- Hooks into the game are optional: if another mod has rewritten a method, that one effect is missing and the game still starts.
- Hooks wrap or adjust results instead of replacing them, so zoom, shader and animation mods keep their part.
- A world effect that throws is switched off and logged.
- Holes move only living things, loose items and pushable vehicles. Armour stands, holograms, item frames, markers and invulnerable entities stay. Packs can exempt more with the entity type tag `blackhole:immune`. Only experience, falling blocks, TNT and projectiles are destroyed; dropped items are held until the hole bursts.

No mod can promise to be compatible with every other one. Tested together with Sodium, Iris (no shader pack), Lithium, FerriteCore, EntityCulling, ImmediatelyFast, ModernFix, Zoomify, Not Enough Animations, First-person Model, 3D Skin Layers, AppleSkin and Mod Menu.

## Flowers

Twenty small flowers (`blackhole:*`; worlds with the older `moreflowers:*` ids are carried over unless a mod called `moreflowers` is installed), listed in the Natural Blocks tab after lily of the valley. They generate in new chunks by biome (plains and meadows, forests, taiga, swamp and jungle, savanna and cherry grove, snowy and mountain; flower forests have all of them), spread from bone meal, go into flower pots, make dye and suspicious stew, compost, burn and feed bees.
