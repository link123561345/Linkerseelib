package dev.linkersee.undertow.test;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;

/** Starves and then drowns a real player and expects the matching effects. */
public class SurvivalTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getServer().runCommand("difficulty normal");
            world.getServer().runCommand("gamemode survival @a");
            world.getServer().runCommand("effect give @a minecraft:hunger 60 255 true");
            context.waitFor(client -> applied(client, "grade_"), 1200);
            context.takeScreenshot("hungry");
            world.getServer().runCommand("execute at @a run fill ~-1 ~ ~-1 ~1 ~3 ~1 minecraft:water");
            context.waitFor(client -> applied(client, "focus_"), 600);
            context.takeScreenshot("drowning");
        }
    }

    private static boolean applied(Minecraft client, String prefix) {
        return client.gameRenderer.getAppliedPostEffects().stream()
                .anyMatch(id -> id.getNamespace().equals("linkerseelib") && id.getPath().startsWith(prefix));
    }
}
