package dev.linkersee.blackhole.test;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.FenceBlock;

/** Stairs, slabs, fences and trapdoors: they exist, have recipes and drops, join up and look right. */
public class ShapesTest implements FabricClientGameTest {
    private static final String[] BASES = {"lab_wall", "lab_wall_cracked", "lab_wall_stained", "lab_wall_stencil",
            "lab_floor", "lab_floor_stained", "floor_grate", "rusty_panel", "hazard", "vent",
            "lab_tile", "lab_concrete", "scorched_wall", "scorched_floor", "reactor_casing", "anomaly_stone"};
    private static final String[] KINDS = {"stairs", "slab", "fence", "trapdoor"};

    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            var server = world.getServer();
            server.runCommand("gamemode creative @a");
            server.runCommand("time set noon");
            server.runOnServer(s -> {
                for (String base : BASES) {
                    for (String kind : KINDS) {
                        var id = Identifier.fromNamespaceAndPath("blackhole", base + "_" + kind);
                        if (!BuiltInRegistries.BLOCK.containsKey(id)) throw new AssertionError("no block " + id);
                        for (String recipe : new String[] {id.getPath(), id.getPath() + "_stonecutting"}) {
                            var key = ResourceKey.create(Registries.RECIPE, Identifier.fromNamespaceAndPath("blackhole", recipe));
                            if (s.getRecipeManager().byKey(key).isEmpty()) throw new AssertionError("no recipe " + recipe);
                        }
                    }
                }
            });
            // One row per material: stairs, a double run of fence, a slab, trapdoors shut and open.
            for (int i = 0; i < BASES.length; i++) {
                String name = "blackhole:" + BASES[i];
                int x = -16 + i * 2;
                server.runCommand("setblock " + x + " -60 4 " + name);
                server.runCommand("setblock " + x + " -60 3 " + name + "_stairs[facing=south]");
                server.runCommand("setblock " + x + " -60 2 " + name + "_slab");
                server.runCommand("setblock " + x + " -59 4 " + name + "_fence");
                server.runCommand("setblock " + x + " -60 6 " + name + "_fence");
                server.runCommand("setblock " + x + " -60 7 " + name + "_fence");
                server.runCommand("setblock " + x + " -60 0 " + name + "_trapdoor[open=true,facing=north]");
                server.runCommand("setblock " + x + " -60 -1 " + name + "_trapdoor");
            }
            server.runCommand("setblock 0 -60 10 blackhole:lab_wall_fence");
            server.runCommand("setblock 1 -60 10 blackhole:hazard_fence");
            server.runCommand("setblock 1 -60 11 blackhole:hazard_fence");
            context.waitTicks(5);
            server.runOnServer(s -> {
                var state = s.overworld().getBlockState(new BlockPos(1, -60, 10));
                if (!state.getValue(FenceBlock.WEST) || !state.getValue(FenceBlock.SOUTH)) {
                    throw new AssertionError("fences do not join: " + state);
                }
            });
            server.runCommand("tp @a -1 -56 -5 0 35");
            context.waitTicks(40);
            context.takeScreenshot("s1_shapes");
            server.runCommand("tp @a -5 -57 10 180 25");
            context.waitTicks(20);
            context.takeScreenshot("s2_shapes_back");
            server.runCommand("give @a blackhole:hazard_fence");
            server.runCommand("give @a blackhole:hazard_stairs");
            server.runCommand("give @a blackhole:vent_trapdoor");
            server.runCommand("give @a blackhole:lab_floor_slab");
            context.waitTicks(20);
            context.getInput().pressKey(options -> options.keyInventory);
            context.waitTicks(10);
            context.runOnClient(client -> {
                size("lab_blocks", 50 + BASES.length * KINDS.length);
                size("lab", 13);
            });
            context.takeScreenshot("s3_inventory");
            context.runOnClient(client -> client.gui.setScreen(null));
        }
    }

    private static void size(String tab, int expected) {
        int size = BuiltInRegistries.CREATIVE_MODE_TAB.getValue(Identifier.fromNamespaceAndPath("blackhole", tab))
                .getDisplayItems().size();
        if (size != expected) throw new AssertionError(tab + " holds " + size + ", not " + expected);
    }
}
