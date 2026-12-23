package dev.linkersee.blackhole.test;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.resources.Identifier;

/** Lives through one hole and takes a picture of every phase, then one in survival for the physical side. */
public class HoleTest implements FabricClientGameTest {
    private int age;

    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            var server = world.getServer();
            server.runCommand("gamemode spectator @a");
            server.runCommand("time set 12800");
            server.runCommand("execute as @p at @s run tp @s ~ ~3 ~ 0 -3");
            context.waitTicks(60);
            context.waitFor(client -> client.getShaderManager().getPostChain(
                    Identifier.fromNamespaceAndPath("blackhole", "hole"), LevelTargetBundle.MAIN_TARGETS) != null);

            server.runCommand("execute at @p positioned ~ ~-3.5 ~21 run blackhole spawn 2 16");
            age = 0;
            shot(context, 9, "01_light");
            shot(context, 16, "02_ignition");
            shot(context, 30, "03_opening");
            shot(context, 55, "04_forming");
            shot(context, 100, "05_stable");
            server.runCommand("execute as @p at @s run tp @s ~ ~1.3 ~7 0 0");
            shot(context, 130, "06_close");
            server.runCommand("execute as @p at @s run tp @s ~ ~6 ~-2 0 30");
            shot(context, 160, "07_above");
            server.runCommand("time set 18000");
            server.runCommand("execute as @p at @s run tp @s ~9 ~-7.3 ~-3 40 0");
            shot(context, 200, "08_night_side");
            server.runCommand("execute as @p at @s run tp @s ~-9 ~ ~-2 0 -3");
            shot(context, 240, "09_night");
            shot(context, 292, "10_collapse");
            shot(context, 314, "11_collapse_end");
            shot(context, 326, "12_burst");
            shot(context, 335, "13_shockwave");
            shot(context, 350, "14_afterglow");
            shot(context, 400, "15_gone");

            server.runCommand("gamemode survival @a");
            server.runCommand("effect give @a minecraft:resistance 60 4 true");
            server.runCommand("execute as @p at @s run tp @s ~ ~-3 ~ 0 -5");
            context.waitTicks(20);
            server.runCommand("execute at @p run summon minecraft:pig ~3 ~1 ~10");
            server.runCommand("execute at @p positioned ~ ~ ~12 run blackhole spawn 2 8 true");
            age = 0;
            shot(context, 90, "16_survival");
            shot(context, 230, "17_survival_after");
        }
    }

    private void shot(ClientGameTestContext context, int at, String name) {
        context.waitTicks(at - age);
        age = at;
        context.takeScreenshot(name);
    }
}
