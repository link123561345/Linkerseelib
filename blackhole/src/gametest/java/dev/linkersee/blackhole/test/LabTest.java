package dev.linkersee.blackhole.test;

import dev.linkersee.blackhole.lab.IncineratorItem;
import dev.linkersee.blackhole.lab.LabBlocks;
import dev.linkersee.blackhole.lab.LabLayout;
import dev.linkersee.blackhole.lab.Sanitar;
import dev.linkersee.blackhole.lab.TerminalBlockEntity;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;

/** Plays the dungeon from start to reward, and checks that world generation knows the structure. */
public class LabTest implements FabricClientGameTest {
    private static final BlockPos FLOOR = new BlockPos(0, -40, 0);
    // The command seeds a laboratory with where it stands, so the test knows its plan.
    private static final LabLayout LAYOUT = new LabLayout(FLOOR.asLong());

    @Override
    public void runTest(ClientGameTestContext context) {
        naturalGeneration(context);
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            var server = world.getServer();
            server.runCommand("gamemode survival @a");
            server.runCommand("effect give @a minecraft:resistance 600 4 true");
            server.runCommand("gamerule spawn_monsters false");
            server.runCommand("time set midnight");
            context.waitTicks(20);
            boolean known = server.computeOnServer(s -> s.registryAccess().lookupOrThrow(Registries.STRUCTURE)
                    .containsKey(Identifier.fromNamespaceAndPath("blackhole", "lab")));
            if (!known) throw new AssertionError("the lab structure did not load");
            server.runCommand("place structure blackhole:lab 640 -60 640");
            server.runCommand("tp @a 0.5 -39 4.5");
            context.waitTicks(10);
            server.runCommand("blackhole lab 0 -40 0");
            context.waitTicks(40);
            server.runOnServer(s -> {
                var staff = s.overworld().getEntitiesOfClass(Sanitar.class,
                        new net.minecraft.world.phys.AABB(FLOOR).inflate(120, 20, 140));
                long armed = staff.stream().filter(m -> m.burner() && !m.getMainHandItem().isEmpty()).count();
                System.out.println("LabTest: style " + LAYOUT.style + ", rooms " + LAYOUT.rooms().size() + ", data halls "
                        + LAYOUT.rooms(LabLayout.Type.DATACENTRE).size() + ", staff loaded " + staff.size() + ", armed " + armed);
                if (staff.isEmpty() || armed == 0) throw new AssertionError("no armed staff: " + staff.size() + " / " + armed);
                for (Sanitar mob : staff) {
                    if (!mob.burner()) continue;
                    int fuel = IncineratorItem.fuel(mob.getMainHandItem());
                    if (fuel < 5 || fuel > 78) throw new AssertionError("staff fuel: " + fuel);
                }
            });
            server.runCommand("kill @e[type=blackhole:sanitar]");
            server.runCommand("kill @e[type=blackhole:sanitar_burner]");
            server.runCommand("kill @e[type=blackhole:head_scientist]");
            context.waitTicks(30);

            // Posed staff, so their models can be looked at.
            server.runCommand("summon blackhole:sanitar -1.2 -39 11 {NoAI:1b,Rotation:[180f,0f],Tags:[\"pose\"]}");
            server.runCommand("summon blackhole:sanitar_burner 1.2 -39 11 {NoAI:1b,Rotation:[180f,0f],Tags:[\"pose\"],"
                    + "equipment:{mainhand:{id:\"blackhole:incinerator\",count:1}}}");
            server.runCommand("effect give @a minecraft:night_vision 600 0 true");
            view(context, server, 0.5, 1.0, 8.4, 0, 8, "00c_staff");
            view(context, server, 3.6, 1.0, 9.0, 55, 8, "00d_staff_side");
            server.runCommand("tp @e[type=blackhole:sanitar] 6 -39 11");
            view(context, server, 4.2, 1.0, 11.0, 90, 8, "00d2_burner_profile");
            server.runCommand("kill @e[tag=pose]");
            context.waitTicks(25);
            view(context, server, 0.5, 1.5, 22.5, 0, 5, "00e_corridor");
            view(context, server, -14.5, 1.5, 12.5, 90, -5, "00f_screens");

            // A live burner and the player's own incinerator.
            server.runCommand("tp @a 0.5 -39 8.5 0 0");
            server.runCommand("summon blackhole:sanitar_burner 0.5 -39 13 {equipment:{mainhand:{id:\"blackhole:incinerator\",count:1}}}");
            context.waitTicks(32);
            context.takeScreenshot("00g_burner_fires");
            // The same from the side: the weapon must be level in its hands.
            server.runCommand("gamemode spectator @a");
            server.runCommand("tp @a 4.5 -39 10.5 90 5");
            context.waitTicks(10);
            server.runCommand("tp @e[type=blackhole:sanitar_burner] 0.5 -39 13");
            context.waitTicks(8);
            context.takeScreenshot("00g2_burner_side_a");
            context.waitTicks(30);
            context.takeScreenshot("00g3_burner_side_b");
            server.runCommand("gamemode survival @a");
            server.runCommand("effect give @a minecraft:resistance 600 4 true");
            server.runCommand("kill @e[type=blackhole:sanitar]");
            server.runCommand("kill @e[type=blackhole:sanitar_burner]");
            server.runCommand("kill @e[type=blackhole:head_scientist]");
            server.runCommand("item replace entity @a weapon.mainhand with blackhole:incinerator");
            context.runOnClient(client -> client.player.getInventory().setSelectedSlot(0));
            context.waitTicks(30);
            context.getInput().holdKey(options -> options.keyUse);
            context.waitTicks(20);
            context.takeScreenshot("00h_player_fires");
            context.runOnClient(client -> client.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
            context.waitTicks(6);
            context.takeScreenshot("00i_fire_behind");
            server.runCommand("effect clear @a minecraft:night_vision");
            server.runCommand("tp @a 0.5 -39 10.5 90 0");
            context.waitTicks(6);
            context.runOnClient(client -> client.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
            context.waitTicks(6);
            context.takeScreenshot("00j_fire_front");
            context.getInput().releaseKey(options -> options.keyUse);
            context.runOnClient(client -> client.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
            context.waitTicks(10);
            server.runOnServer(s -> {
                int fuel = IncineratorItem.fuel(s.getPlayerList().getPlayers().get(0).getMainHandItem());
                if (fuel >= 100 || fuel < 80) throw new AssertionError("fuel after firing: " + fuel);
            });

            // The gauge at different levels, then loading a canister.
            server.runCommand("item replace entity @a weapon.mainhand with blackhole:incinerator[damage=55]");
            context.waitTicks(30);
            context.takeScreenshot("00k_gauge_45");
            server.runCommand("item replace entity @a weapon.mainhand with blackhole:incinerator[damage=100]");
            server.runCommand("give @a blackhole:gas_canister 3");
            context.waitTicks(30);
            context.takeScreenshot("00l_gauge_empty");
            context.getInput().holdKey(options -> options.keyUse);
            context.waitTicks(2);
            context.getInput().releaseKey(options -> options.keyUse);
            context.waitTicks(14);
            context.takeScreenshot("00m_reloading");
            context.waitTicks(30);
            server.runOnServer(s -> {
                var player = s.getPlayerList().getPlayers().get(0);
                int fuel = IncineratorItem.fuel(player.getMainHandItem());
                if (fuel != 100) throw new AssertionError("not reloaded: " + fuel);
                int left = player.getInventory().countItem(dev.linkersee.blackhole.lab.LabMobs.CANISTER);
                if (left != 2) throw new AssertionError("canisters left: " + left);
            });
            context.takeScreenshot("00n_loaded");

            // A shot made with the commands.
            server.runCommand("tp @a 0.5 -39 6 0 5");
            context.waitTicks(5);
            context.runOnClient(client -> client.player.connection.sendCommand("cine point"));
            server.runCommand("tp @a -5 -37 14 -40 15");
            context.waitTicks(5);
            context.runOnClient(client -> {
                client.player.connection.sendCommand("cine fov 45");
                client.player.connection.sendCommand("cine point 2");
                client.player.connection.sendCommand("cine save test");
                client.player.connection.sendCommand("cine load test");
                client.player.connection.sendCommand("cine play");
            });
            context.waitTicks(30);
            context.runOnClient(client -> {
                if (!dev.linkersee.lib.Cinematic.playing()) throw new AssertionError("the shot does not play");
            });
            context.takeScreenshot("00o_own_shot");
            context.waitTicks(40);
            context.runOnClient(client -> {
                if (dev.linkersee.lib.Cinematic.playing() || client.gui.hud.isHidden()) {
                    throw new AssertionError("the shot did not end cleanly");
                }
            });
            server.runCommand("clear @a");
            context.waitTicks(10);

            view(context, server, 0.5, 2.5, 12.5, 0, 8, "01_hall");
            view(context, server, 0.5, 2.5, 21.5, 0, 15, "02_terminal");
            server.runCommand("gamemode spectator @a");
            server.runCommand("effect give @a minecraft:night_vision 600 0 true");
            int n = 0;
            for (LabLayout.Type type : LabLayout.Type.values()) {
                var room = LAYOUT.rooms(type).stream().findFirst();
                if (room.isEmpty()) continue;
                look(context, server, room.get(), "03_" + (char) ('a' + n++) + "_" + type.name().toLowerCase(java.util.Locale.ROOT));
            }
            // The stairs, from the foot and from the top.
            var well = LAYOUT.rooms(LabLayout.Type.STAIRS).stream().filter(r -> r.y() == 0).findFirst().orElseThrow();
            BlockPos landing = well.centre(FLOOR);
            server.runCommand("tp @a " + (landing.getX() - 7.3) + " " + (landing.getY() - 11) + " " + (landing.getZ() - 5.5) + " -90 -30");
            context.waitTicks(20);
            context.takeScreenshot("04a_stairs_up");
            server.runCommand("tp @a " + (landing.getX() + 7.5) + " " + (landing.getY() + 2) + " " + (landing.getZ() - 5.5) + " 90 35");
            context.waitTicks(20);
            context.takeScreenshot("04b_stairs_down");
            server.runCommand("tp @a 0.5 40 20 0 90");
            context.waitTicks(40);
            context.takeScreenshot("04_from_above");
            server.runCommand("gamemode survival @a");
            server.runCommand("effect give @a minecraft:resistance 600 4 true");

            BlockPos at = LAYOUT.terminal(FLOOR);
            var halls = LAYOUT.rooms(LabLayout.Type.DATACENTRE);
            server.runCommand("tp @a 0.5 -39 " + (at.getZ() - 3.5) + " 0 15");
            context.waitTicks(20);
            server.runOnServer(s -> {
                var terminal = (TerminalBlockEntity) s.overworld().getBlockEntity(at);
                terminal.use(s.getPlayerList().getPlayers().get(0));
                if (terminal.racksLeft() != halls.size() * 16) throw new AssertionError("racks: " + terminal.racksLeft());
                if (terminal.hallsLeft() != halls.size()) throw new AssertionError("halls: " + terminal.hallsLeft());
            });
            server.runCommand("kill @e[type=blackhole:sanitar]");
            server.runCommand("kill @e[type=blackhole:sanitar_burner]");
            server.runCommand("kill @e[type=blackhole:head_scientist]");
            context.waitTicks(30);
            view(context, server, 0.5, 1.5, 9.5, 0, 0, "06a_ignition");
            context.waitTicks(30);
            view(context, server, 0.5, 1.5, 10.5, 0, 0, "06b_stable");
            view(context, server, 0.5, 1.5, 12.5, 0, 0, "06c_near");
            context.waitTicks(100);

            // Every hall is visited and wrecked, as a player would do it.
            for (int i = 0; i < halls.size(); i++) {
                BlockPos centre = halls.get(i).centre(FLOOR);
                server.runCommand("tp @a " + (centre.getX() + 0.5) + " " + (centre.getY() + 1) + " " + (centre.getZ() - 5.5) + " 0 10");
                context.waitTicks(40);
                context.takeScreenshot("07_hall_live_" + i);
                server.runOnServer(s -> {
                    for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-5, 1, -5), centre.offset(5, 2, 5))) {
                        if (s.overworld().getBlockState(pos).is(LabBlocks.SERVER)) s.overworld().destroyBlock(pos, false);
                    }
                });
                context.waitTicks(15);
            }
            // Let the ending play out.
            context.waitTicks(340);
            context.takeScreenshot("08_reward");
            server.runOnServer(s -> {
                var player = s.getPlayerList().getPlayers().get(0);
                var done = s.getAdvancements().get(Identifier.fromNamespaceAndPath("blackhole", "new_world"));
                if (!player.getAdvancements().getOrStartProgress(done).isDone()) throw new AssertionError("no advancement");
                if (!player.getInventory().contains(new net.minecraft.world.item.ItemStack(LabBlocks.ARTIFACT))) {
                    throw new AssertionError("no artefact");
                }
                if (!s.overworld().getForceLoadedChunks().isEmpty()) throw new AssertionError("chunk left forced");
            });
            context.runOnClient(client -> client.player.getInventory().setSelectedSlot(0));
            context.waitTicks(10);
            context.takeScreenshot("09_artifact");

            // The other two kinds of the same building, side by side with this one.
            int x = 400;
            for (LabLayout.Style style : LabLayout.Style.values()) {
                server.runCommand("gamemode spectator @a");
                server.runCommand("tp @a " + x + ".5 -39 4.5");
                context.waitTicks(20);
                server.runCommand("blackhole lab " + x + " -40 0 " + style.name().toLowerCase(java.util.Locale.ROOT));
                context.waitTicks(20);
                server.runCommand("kill @e[type=blackhole:sanitar]");
                server.runCommand("kill @e[type=blackhole:sanitar_burner]");
            server.runCommand("kill @e[type=blackhole:head_scientist]");
                server.runCommand("tp @a " + x + ".5 -38 13.5 0 8");
                context.waitTicks(40);
                context.takeScreenshot("11_style_" + style.name().toLowerCase(java.util.Locale.ROOT));
                var other = new LabLayout(new BlockPos(x, -40, 0).asLong());
                var room = other.rooms(LabLayout.Type.OFFICE).getFirst();
                server.runCommand("effect give @a minecraft:night_vision 60 0 true");
                BlockPos centre = room.centre(new BlockPos(x, -40, 0));
                server.runCommand("tp @a " + (centre.getX() - 0.7) + " " + (centre.getY() + 1.8) + " " + (centre.getZ() - 4.4) + " -10 25");
                context.waitTicks(30);
                context.takeScreenshot("12_room_" + style.name().toLowerCase(java.util.Locale.ROOT));
                x += 400;
            }
        }
    }

    /** From just inside a corner of a room, towards its middle. */
    private static void look(ClientGameTestContext context, net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server,
            LabLayout.Room room, String name) {
        BlockPos centre = room.centre(FLOOR);
        double back = room.half() - 0.4;
        server.runCommand("tp @a " + (centre.getX() + 0.5 - 1.2) + " " + (centre.getY() + 1.6) + " " + (centre.getZ() + 0.5 - back)
                + " -10 20");
        context.waitTicks(30);
        context.takeScreenshot(name);
    }

    /** In an ordinary world: find a laboratory the generator placed by itself and look at it. */
    private static void naturalGeneration(ClientGameTestContext context) {
        try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).create()) {
            var server = world.getServer();
            server.runCommand("gamemode spectator @a");
            server.runCommand("time set noon");
            BlockPos found = server.computeOnServer(s -> {
                var level = s.overworld();
                var lab = s.registryAccess().lookupOrThrow(Registries.STRUCTURE)
                        .get(Identifier.fromNamespaceAndPath("blackhole", "lab")).orElseThrow();
                var hit = level.getChunkSource().getGenerator().findNearestMapStructure(
                        level, net.minecraft.core.HolderSet.direct(lab), BlockPos.ZERO, 100, false);
                if (hit == null) throw new AssertionError("no laboratory generates near spawn");
                return hit.getFirst();
            });
            int x = (found.getX() >> 4 << 4) + 8;
            int z = (found.getZ() >> 4 << 4) + 8;
            server.runCommand("tp @a " + x + " 200 " + z);
            context.waitTicks(200);
            BlockPos terminal = server.computeOnServer(s -> {
                var level = s.overworld();
                for (int y = level.getMinY(); y < 200; y++) {
                    BlockPos at = new BlockPos(x, y, z + 26);
                    if (level.getBlockState(at).is(LabBlocks.TERMINAL)) return at;
                }
                throw new AssertionError("no terminal under " + x + " " + z);
            });
            int surface = server.computeOnServer(s -> s.overworld().getHeight(
                    net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x + 2, z + 2));
            System.out.println("LabTest: natural lab " + x + " " + z + ", terminal y " + terminal.getY() + ", surface " + surface);
            server.runCommand("tp @a " + x + " " + (surface + 5) + " " + (z + 8) + " 180 35");
            context.waitTicks(100);
            context.takeScreenshot("00a_entrance");
            server.runCommand("tp @a " + x + " " + (terminal.getY() + 0.5) + " " + (z + 14) + " 0 8");
            context.waitTicks(40);
            context.takeScreenshot("00b_underground");

            // The whole ending, over real ground.
            server.runCommand("gamemode survival @a");
            server.runCommand("time set 13000");
            server.runCommand("tp @a " + x + " " + terminal.getY() + " " + (terminal.getZ() - 4) + " 0 10");
            context.waitTicks(20);
            server.runOnServer(s -> ((TerminalBlockEntity) s.overworld().getBlockEntity(terminal))
                    .use(s.getPlayerList().getPlayers().get(0)));
            server.runCommand("kill @e[type=blackhole:sanitar]");
            server.runCommand("kill @e[type=blackhole:sanitar_burner]");
            server.runCommand("kill @e[type=blackhole:head_scientist]");
            context.waitTicks(20);
            // Which halls this one has depends on the world, so they are searched for around the terminal.
            server.runOnServer(s -> {
                for (BlockPos pos : BlockPos.betweenClosed(terminal.offset(-100, -13, -100), terminal.offset(100, -11, 100))) {
                    if (s.overworld().getBlockState(pos).is(LabBlocks.SERVER)) s.overworld().destroyBlock(pos, false);
                }
            });
            int[] moments = {12, 26, 55, 90, 125, 160, 200, 232, 250, 310};
            int now = 0;
            // The terminal notices within half a second.
            context.waitTicks(10);
            for (int i = 0; i < moments.length; i++) {
                context.waitTicks(moments[i] - now);
                now = moments[i];
                context.takeScreenshot("10_" + (char) ('a' + i) + "_finale_" + moments[i]);
            }
        }
    }

    private static void view(ClientGameTestContext context, net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server,
            double x, double above, double z, float yaw, float pitch, String name) {
        server.runCommand("tp @a " + x + " " + (FLOOR.getY() + above - 0.5) + " " + z + " " + yaw + " " + pitch);
        context.waitTicks(15);
        context.takeScreenshot(name);
    }
}
