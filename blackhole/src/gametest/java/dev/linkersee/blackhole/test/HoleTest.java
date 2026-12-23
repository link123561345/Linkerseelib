package dev.linkersee.blackhole.test;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Display;

/** Spawns a hole that tears blocks, then expects the distortion and a full cleanup. */
public class HoleTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getServer().runCommand("gamemode survival @a");
            world.getServer().runCommand("effect give @a minecraft:resistance 60 4 true");
            context.waitTicks(40);
            world.getServer().runCommand("execute at @p run summon minecraft:pig ~4 ~ ~9");
            world.getServer().runCommand("execute at @p positioned ~ ~ ~9 run blackhole spawn 2 8 true");
            context.waitFor(client -> displays(client) > 50, 100);
            context.waitFor(client -> client.gameRenderer.getAppliedPostEffects().stream()
                    .anyMatch(id -> id.getPath().startsWith("warp_")), 200);
            context.takeScreenshot("black_hole");
            context.waitFor(client -> displays(client) == 0, 400);
            context.takeScreenshot("burst");
        }
    }

    private static int displays(Minecraft client) {
        int count = 0;
        for (var entity : client.level.entitiesForRendering()) {
            if (entity instanceof Display) count++;
        }
        return count;
    }
}
