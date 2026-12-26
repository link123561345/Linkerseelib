package dev.linkersee.blackhole.test;

import dev.linkersee.lib.Cinematic;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;

/** Who sees the ending, and what a hole leaves alone. */
public class FinaleTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            var server = world.getServer();
            server.runCommand("gamemode creative @a");
            server.runCommand("time set noon");
            server.runCommand("tp @a 0.5 -60 0.5 0 0");
            context.waitTicks(40);

            server.runCommand("execute positioned 700 -60 0 run blackhole finale");
            context.waitTicks(20);
            if (context.computeOnClient(client -> Cinematic.playing())) {
                throw new AssertionError("shown from 700 blocks away");
            }
            context.waitTicks(320);

            // Within range but far from the land itself: the hole is seen on the horizon.
            server.runCommand("execute positioned 450 -60 120 run blackhole finale");
            context.waitTicks(20);
            if (!context.computeOnClient(client -> Cinematic.playing())) {
                throw new AssertionError("not shown from 466 blocks away");
            }
            context.waitTicks(70);
            context.takeScreenshot("50_distant_open");
            context.waitTicks(100);
            context.takeScreenshot("51_distant_full");
            context.waitTicks(45);
            context.takeScreenshot("52_distant_burst");
            context.waitFor(client -> !Cinematic.playing());
            context.waitTicks(60);

            server.runCommand("execute positioned 20 -60 20 run blackhole finale");
            context.waitTicks(160);
            context.takeScreenshot("53_near");
            context.waitFor(client -> !Cinematic.playing());
            context.waitTicks(60);

            // Things other mods build from stay where they are; items are held, never destroyed.
            server.runCommand("summon minecraft:text_display 2 -58 20");
            server.runCommand("summon minecraft:armor_stand 2 -58 21 {NoGravity:1b}");
            server.runCommand("summon minecraft:item 1 -58 20 {Item:{id:\"minecraft:dirt\"},NoGravity:1b}");
            server.runCommand("execute positioned 0 -64 20 run blackhole spawn 2 6");
            context.waitTicks(100);
            server.runOnServer(s -> {
                var box = new AABB(new BlockPos(1, -58, 20)).inflate(12);
                var level = s.overworld();
                int displays = level.getEntitiesOfClass(Display.class, box).size();
                int stands = level.getEntitiesOfClass(ArmorStand.class, box).size();
                int items = level.getEntitiesOfClass(ItemEntity.class, box).size();
                if (displays != 1 || stands != 1 || items != 1) {
                    throw new AssertionError("displays " + displays + ", stands " + stands + ", items " + items);
                }
            });
        }
    }
}
