package dev.linkersee.blackhole.test;

import dev.linkersee.blackhole.lab.LabBlocks;
import dev.linkersee.blackhole.lab.TerminalBlockEntity;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;

/** Plays the dungeon from start to reward, and checks that world generation knows the structure. */
public class LabTest implements FabricClientGameTest {
    private static final BlockPos FLOOR = new BlockPos(0, -60, 0);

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
            server.runCommand("place structure blackhole:lab 320 -60 320");
            server.runCommand("blackhole lab 0 -60 0");
            context.waitTicks(20);

            view(context, server, 0.5, 2.5, 7.5, 0, 8, "01_hall");
            view(context, server, 0.5, 2.5, 15.5, 0, 15, "02_terminal");
            view(context, server, -12.5, 1.5, 12.5, 90, 5, "03_archive");
            view(context, server, 11.5, 1.5, 12.5, -90, 5, "04_containment");
            view(context, server, 0.5, 1.5, 36.5, 0, 8, "05_datacentre_dark");

            server.runCommand("tp @a 0.5 -59 15.5 0 15");
            context.waitTicks(10);
            server.runOnServer(s -> {
                var terminal = (TerminalBlockEntity) s.overworld().getBlockEntity(FLOOR.offset(0, 1, 19));
                terminal.use(s.getPlayerList().getPlayers().get(0));
                if (terminal.racksLeft() != 32) throw new AssertionError("racks: " + terminal.racksLeft());
            });
            context.waitTicks(30);
            view(context, server, 0.5, 1.5, 4.5, 0, 0, "06a_ignition");
            context.waitTicks(30);
            view(context, server, 0.5, 1.5, 5.5, 0, 0, "06b_stable");
            view(context, server, 0.5, 1.5, 7.5, 0, 0, "06c_near");
            context.waitTicks(140);
            view(context, server, -6.5, 2.0, 7.5, -30, 8, "06d_hall_later");
            view(context, server, 0.5, 1.5, 36.5, 0, 8, "07_datacentre_live");

            server.runOnServer(s -> {
                for (BlockPos pos : BlockPos.betweenClosed(FLOOR.offset(-8, 1, 35), FLOOR.offset(8, 2, 47))) {
                    if (s.overworld().getBlockState(pos).is(LabBlocks.SERVER)) s.overworld().destroyBlock(pos, false);
                }
            });
            context.waitTicks(40);
            context.takeScreenshot("08_reward");
            server.runOnServer(s -> {
                var player = s.getPlayerList().getPlayers().get(0);
                var done = s.getAdvancements().get(Identifier.fromNamespaceAndPath("blackhole", "new_world"));
                if (!player.getAdvancements().getOrStartProgress(done).isDone()) throw new AssertionError("no advancement");
                if (!player.getInventory().contains(new net.minecraft.world.item.ItemStack(LabBlocks.ARTIFACT))) {
                    throw new AssertionError("no artefact");
                }
            });
            context.runOnClient(client -> client.player.getInventory().setSelectedSlot(0));
            context.waitTicks(10);
            context.takeScreenshot("09_artifact");
        }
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
                    BlockPos at = new BlockPos(x, y, z + 19);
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
            server.runCommand("tp @a " + x + " " + (terminal.getY() + 0.5) + " " + (z + 8) + " 0 8");
            context.waitTicks(40);
            context.takeScreenshot("00b_underground");
        }
    }

    private static void view(ClientGameTestContext context, net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server,
            double x, double above, double z, float yaw, float pitch, String name) {
        server.runCommand("tp @a " + x + " " + (FLOOR.getY() + above - 0.5) + " " + z + " " + yaw + " " + pitch);
        context.waitTicks(15);
        context.takeScreenshot(name);
    }
}
