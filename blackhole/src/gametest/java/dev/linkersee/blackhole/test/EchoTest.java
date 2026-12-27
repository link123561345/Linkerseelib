package dev.linkersee.blackhole.test;

import dev.linkersee.blackhole.BlackHoleMod;
import dev.linkersee.blackhole.lab.Echo;
import dev.linkersee.blackhole.lab.LabGear;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;

/** The echo, the counter in the hand, the grenade and what the artifact does now. */
public class EchoTest implements FabricClientGameTest {
    private static final AABB AROUND = new AABB(new BlockPos(0, -60, 0)).inflate(40);

    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            var server = world.getServer();
            server.runCommand("gamemode survival @a");
            server.runCommand("effect give @a minecraft:resistance 600 4 true");
            server.runCommand("gamerule spawn_monsters false");
            server.runCommand("time set noon");
            server.runCommand("tp @a 0.5 -60 0.5 0 5");
            context.waitTicks(40);

            // Looked at, it stands where it is.
            server.runCommand("summon blackhole:echo 0.5 -60 9.5 {Rotation:[180f,0f]}");
            context.waitTicks(10);
            double before = echoZ(server);
            context.waitTicks(40);
            context.takeScreenshot("60_echo_watched");
            double held = echoZ(server);
            if (Math.abs(held - before) > 0.3) throw new AssertionError("moved while watched: " + before + " -> " + held);

            // Looked away from, it comes.
            server.runCommand("tp @a 0.5 -60 0.5 180 5");
            context.waitTicks(30);
            double after = echoZ(server);
            if (held - after < 2) throw new AssertionError("did not move unwatched: " + held + " -> " + after + server.computeOnServer(s -> {
                var echo = s.overworld().getEntitiesOfClass(Echo.class, AROUND).getFirst();
                var player = s.getPlayerList().getPlayers().getFirst();
                return "; watched " + echo.watched() + ", target " + echo.getTarget() + ", path "
                        + echo.getNavigation().getPath() + ", age " + echo.tickCount + ", yaw " + player.getYRot()
                        + ", view " + player.getViewVector(1) + ", creative " + player.isCreative() + ", at "
                        + player.position() + ", difficulty " + s.overworld().getDifficulty() + ", simulation "
                        + s.getPlayerList().getSimulationDistance() + ", ground " + echo.onGround();
            }));

            server.runCommand("item replace entity @a weapon.mainhand with blackhole:geiger_counter");
            server.runCommand("tp @a 0.5 -60 0.5 0 5");
            context.waitTicks(30);
            context.takeScreenshot("61_geiger");

            server.runCommand("damage @e[type=blackhole:echo,limit=1] 100 minecraft:player_attack by @p");
            context.waitTicks(25);
            server.runOnServer(s -> {
                // It may already have been picked up: the echo dies close by.
                boolean carried = s.getPlayerList().getPlayers().getFirst().getInventory()
                        .countItem(LabGear.SHARD) > 0;
                if (!carried && s.overworld().getEntitiesOfClass(ItemEntity.class, AROUND,
                        e -> e.getItem().is(LabGear.SHARD)).isEmpty()) {
                    throw new AssertionError("the echo left no shard");
                }
            });
            server.runCommand("kill @e[type=item]");

            server.runCommand("item replace entity @a weapon.mainhand with blackhole:singularity_grenade");
            server.runCommand("tp @a 0.5 -60 0.5 0 -10");
            context.waitTicks(10);
            context.getInput().pressKey(options -> options.keyUse);
            context.waitTicks(12);
            context.takeScreenshot("62_grenade_flight");
            context.waitTicks(40);
            context.takeScreenshot("63_grenade_hole");
            holes(server, 1);
            context.waitTicks(160);
            holes(server, 0);

            server.runCommand("item replace entity @a weapon.mainhand with blackhole:hole_artifact");
            server.runCommand("tp @a 0.5 -60 0.5 0 0");
            server.runCommand("summon minecraft:pig 0.5 -60 2.5");
            context.waitTicks(10);
            context.getInput().holdKey(options -> options.keyShift);
            context.waitTicks(5);
            context.getInput().pressKey(options -> options.keyUse);
            context.waitTicks(15);
            context.takeScreenshot("64_pulse");
            context.getInput().releaseKey(options -> options.keyShift);
            server.runOnServer(s -> {
                double far = s.overworld().getEntitiesOfClass(Pig.class, AROUND).stream()
                        .mapToDouble(Pig::getZ).max().orElseThrow();
                if (far < 3.5) throw new AssertionError("the pig was not pushed: " + far);
            });
            // The pulse has its cooldown; the throw waits for it as well.
            context.waitTicks(100);
            context.getInput().pressKey(options -> options.keyUse);
            context.waitTicks(60);
            context.takeScreenshot("65_artifact_hole");
            holes(server, 1);
        }
    }

    private static double echoZ(TestServerContext server) {
        return server.computeOnServer(s -> s.overworld().getEntitiesOfClass(Echo.class, AROUND).getFirst().getZ());
    }

    private static void holes(TestServerContext server, int expected) {
        server.runOnServer(s -> {
            int found = BlackHoleMod.holesNear(s.overworld(), new BlockPos(0, -60, 0), 60);
            if (found != expected) throw new AssertionError("holes: " + found + ", expected " + expected);
        });
    }
}
