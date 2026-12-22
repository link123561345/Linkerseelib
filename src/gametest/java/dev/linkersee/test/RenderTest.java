package dev.linkersee.test;

import dev.linkersee.lib.Channel;
import dev.linkersee.lib.Linkerseelib;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/** Starts a real world to prove the mixins apply and the shaders load. */
public class RenderTest implements FabricClientGameTest {
    private static volatile boolean active;

    @Override
    public void runTest(ClientGameTestContext context) {
        Linkerseelib.register((signals, mixer, dt) -> {
            if (!active) return;
            for (Channel channel : Channel.values()) mixer.request(channel, 1);
        });
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getServer().runCommand("gamemode survival @a");
            context.waitTicks(60);
            context.takeScreenshot("off");
            active = true;
            context.waitTicks(40);
            context.takeScreenshot("on");
            context.waitFor(client -> {
                var applied = client.gameRenderer.getAppliedPostEffects();
                return applied.stream().filter(id -> id.getNamespace().equals("linkerseelib")).count() == 3;
            });
        }
    }
}
