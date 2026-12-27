package dev.linkersee.blackhole.test;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;

/** The horizon set worn, and what the artifact does for an ordinary player. */
public class GearTest implements FabricClientGameTest {
    private static final String[] PIECES = {"helmet", "chestplate", "leggings", "boots"};
    private static final String[] SLOTS = {"head", "chest", "legs", "feet"};

    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            var server = world.getServer();
            server.runCommand("gamemode survival @a");
            server.runCommand("gamerule spawn_monsters false");
            server.runCommand("time set noon");
            server.runCommand("tp @a 0.5 -60 0.5 0 5");
            context.waitTicks(30);
            server.runOnServer(s -> {
                for (String name : new String[] {"helmet", "chestplate", "leggings", "boots", "blade", "pickaxe"}) {
                    var key = ResourceKey.create(Registries.RECIPE,
                            Identifier.fromNamespaceAndPath("blackhole", "horizon_" + name));
                    if (s.getRecipeManager().byKey(key).isEmpty()) throw new AssertionError("no recipe: " + name);
                }
            });
            for (int i = 0; i < 4; i++) {
                server.runCommand("item replace entity @a armor." + SLOTS[i] + " with blackhole:horizon_" + PIECES[i]);
            }
            server.runCommand("item replace entity @a weapon.mainhand with blackhole:horizon_blade");
            context.waitTicks(10);
            check(server, player -> player.getArmorValue() == 20, "armour value");

            context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
            context.waitTicks(20);
            context.takeScreenshot("70_horizon_front");
            context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
            context.waitTicks(10);
            context.takeScreenshot("71_horizon_back");
            context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));

            // A fall of thirty blocks in the whole set.
            server.runCommand("tp @a 0.5 -30 0.5");
            context.waitTicks(60);
            check(server, player -> player.getHealth() == player.getMaxHealth(), "the set did not take the fall");

            server.runCommand("item replace entity @a weapon.offhand with blackhole:hole_artifact");
            server.runCommand("summon minecraft:item 6.5 -60 0.5 {Item:{id:\"minecraft:dirt\"}}");
            context.waitTicks(60);
            check(server, player -> player.getInventory().countItem(net.minecraft.world.item.Items.DIRT) == 1,
                    "the artifact did not draw the item in");

            server.runCommand("spawnpoint @a 40 -60 40");
            server.runCommand("item replace entity @a weapon.offhand with minecraft:air");
            server.runCommand("item replace entity @a weapon.mainhand with blackhole:hole_artifact");
            server.runCommand("tp @a 0.5 -60 0.5 0 -90");
            context.waitTicks(10);
            context.getInput().pressKey(options -> options.keyUse);
            context.waitTicks(30);
            check(server, player -> player.getX() > 30 && player.getZ() > 30, "did not go home");
        }
    }

    private static void check(TestServerContext server, java.util.function.Predicate<ServerPlayer> test, String what) {
        server.runOnServer(s -> {
            var player = s.getPlayerList().getPlayers().getFirst();
            if (!test.test(player)) {
                throw new AssertionError(what + " (health " + player.getHealth() + ", armour " + player.getArmorValue()
                        + ", at " + player.position() + ")");
            }
        });
    }
}
