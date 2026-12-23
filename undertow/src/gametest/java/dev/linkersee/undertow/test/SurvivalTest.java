package dev.linkersee.undertow.test;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import dev.linkersee.undertow.HeadHits;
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
            context.waitFor(client -> heard.stream().anyMatch(id -> id.startsWith("undertow:blast_")), 200);
            context.waitFor(client -> applied(client, "noise_"), 100);
            world.getServer().runCommand("effect clear @a");
            // The blast leaves a short invulnerability window.
            context.waitTicks(40);
            world.getServer().runCommand("damage @p 15");
            context.waitTicks(10);
            context.waitFor(client -> applied(client, "red_"), 200);
            context.waitFor(client -> heard.contains("undertow:faint"), 200);
            context.takeScreenshot("injured");
            world.getServer().runCommand("effect give @a minecraft:instant_health 1 4 true");
            world.getServer().runCommand("effect give @a minecraft:resistance 60 4 true");
            world.getServer().runCommand("tp @p ~ ~ ~ 0 0");
            context.waitTicks(100);
            for (String[] shot : new String[][] {
                    {"egg", "egg", "0.08,-1.0", "5"}, {"snowball", "snow", "0.08,-1.0", "5"}, {"arrow", "arrow", "0.12,-1.5", "6"}}) {
                world.getServer().runCommand("execute at @p run summon minecraft:" + shot[0] + " ~ ~1.62 ~" + shot[3]
                        + " {Motion:[0.0d," + shot[2].replace(",", "d,") + "d]}");
                context.waitFor(client -> HeadHits.showing(shot[1]), 100);
                context.takeScreenshot(shot[1]);
            }
            for (String[] disc : new String[][] {{"13", "vhs_"}, {"cat", "pulse_"}}) {
                world.getServer().runCommand("execute at @p run setblock ~2 ~ ~ minecraft:air");
                context.waitTicks(10);
                world.getServer().runCommand("execute at @p run setblock ~2 ~ ~ minecraft:jukebox");
                world.getServer().runCommand(
                        "execute at @p run item replace block ~2 ~ ~ container.0 with minecraft:music_disc_" + disc[0]);
                context.waitFor(client -> applied(client, disc[1]), 1200);
                context.takeScreenshot("disc_" + disc[0]);
            }
            world.getServer().runCommand("execute at @p run setblock ~2 ~ ~ minecraft:air");
            world.getServer().runCommand("effect give @a minecraft:hunger 60 255 true");
            context.waitFor(client -> applied(client, "grade_"), 1200);
            context.takeScreenshot("hungry");
            world.getServer().runCommand("execute at @a run fill ~-1 ~ ~-1 ~1 ~3 ~1 minecraft:water");
            context.waitFor(client -> applied(client, "focus_"), 600);
            context.waitFor(client -> heard.contains("undertow:choke"), 600);
            context.takeScreenshot("drowning");
        }
    }

    private static boolean applied(Minecraft client, String prefix) {
        return client.gameRenderer.getAppliedPostEffects().stream()
                .anyMatch(id -> id.getNamespace().equals("linkerseelib") && id.getPath().startsWith(prefix));
    }
}
