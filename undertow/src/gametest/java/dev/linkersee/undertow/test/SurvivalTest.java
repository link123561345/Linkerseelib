package dev.linkersee.undertow.test;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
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
            List<String> heard = new CopyOnWriteArrayList<>();
            context.waitTicks(20);
            context.waitFor(client -> {
                client.getSoundManager().addListener((sound, events, range) -> heard.add(sound.getIdentifier().toString()));
                return true;
            });
            world.getServer().runCommand("effect give @a minecraft:resistance 20 4 true");
            world.getServer().runCommand("execute at @a run summon minecraft:tnt ~5 ~1 ~ {fuse:10}");
            context.waitFor(client -> heard.contains("undertow:blast"), 200);
            world.getServer().runCommand("effect clear @a");
            world.getServer().runCommand("damage @p 15");
            context.waitTicks(10);
            System.out.println("after damage: " + context.computeOnClient(client -> client.player.getHealth()
                    + " " + client.gameRenderer.getAppliedPostEffects() + " " + heard));
            context.waitFor(client -> applied(client, "red_"), 200);
            context.waitFor(client -> heard.contains("undertow:faint"), 200);
            context.takeScreenshot("injured");
            world.getServer().runCommand("effect give @a minecraft:instant_health 1 4 true");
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
