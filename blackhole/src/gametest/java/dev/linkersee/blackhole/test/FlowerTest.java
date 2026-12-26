package dev.linkersee.blackhole.test;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;

/** The flowers: planted, potted, listed, and grown by the world itself. */
public class FlowerTest implements FabricClientGameTest {
    private static final String[] NAMES = {"lavender", "hyacinth", "crimson_rose", "golden_marigold", "white_camellia",
        "sky_forget_me_not", "violet_iris", "pink_hibiscus", "amber_chrysanthemum", "midnight_orchid", "snowdrop",
        "buttercup", "magenta_cosmos", "cyan_delphinium", "coral_anemone", "emerald_bell", "black_dahlia",
        "peach_tulip", "silver_edelweiss", "sunburst_zinnia"};

    private static Block block(String name) {
        return BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath("blackhole", name));
    }

    private static boolean ours(Block block) {
        var key = BuiltInRegistries.BLOCK.getKey(block);
        return key.getNamespace().equals("blackhole") && java.util.Arrays.asList(NAMES).contains(key.getPath());
    }

    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            var server = world.getServer();
            server.runCommand("gamemode creative @a");
            server.runCommand("time set noon");
            server.runCommand("tp @a 0.5 -60 0.5 0 30");
            context.waitTicks(20);
            for (int i = 0; i < NAMES.length; i++) {
                server.runCommand("setblock " + (i % 10 - 5) + " -60 " + (4 + i / 10 * 2) + " blackhole:" + NAMES[i]);
                server.runCommand("setblock " + (i % 10 - 5) + " -60 " + (8 + i / 10 * 2) + " blackhole:potted_" + NAMES[i]);
            }
            context.waitTicks(20);
            server.runOnServer(s -> {
                for (int i = 0; i < NAMES.length; i++) {
                    var state = s.overworld().getBlockState(new BlockPos(i % 10 - 5, -60, 4 + i / 10 * 2));
                    if (!state.is(block(NAMES[i])) || !state.is(BlockTags.SMALL_FLOWERS)) {
                        throw new AssertionError("not planted or not a small flower: " + NAMES[i]);
                    }
                    if (s.getRecipeManager().getRecipes().stream()
                            .noneMatch(r -> java.util.Arrays.asList(NAMES).stream().anyMatch(n -> r.id().identifier().getPath().contains(n)))) {
                        throw new AssertionError("no dye recipes");
                    }
                }
            });
            server.runCommand("tp @a 0.0 -58 0.5 0 30");
            context.waitTicks(20);
            context.takeScreenshot("40_flowers");

            // The names from before 7.2 still lead to the same flowers.
            server.runCommand("setblock 0 -60 2 moreflowers:lavender");
            context.waitTicks(5);
            server.runOnServer(s -> {
                if (!s.overworld().getBlockState(new BlockPos(0, -60, 2)).is(block("lavender"))) {
                    throw new AssertionError("an old flower name no longer works");
                }
            });

            context.runOnClient(client -> {
                CreativeModeTabs.tryRebuildTabContents(client.player.connection.enabledFeatures(), false,
                        client.level.registryAccess());
                var tab = BuiltInRegistries.CREATIVE_MODE_TAB.getValueOrThrow(CreativeModeTabs.NATURAL_BLOCKS);
                long listed = tab.getDisplayItems().stream()
                        .filter(stack -> java.util.Arrays.asList(NAMES).contains(BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath()))
                        .count();
                if (listed != NAMES.length) throw new AssertionError("flowers in the tab: " + listed);
            });

            // Bone meal on the grass of a plains brings them up with the others.
            server.runOnServer(s -> {
                var level = s.overworld();
                int found = 0;
                for (int round = 0; round < 3000 && found == 0; round++) {
                    BlockPos ground = new BlockPos(20 + round % 9 * 7, -61, 20 + round / 9 % 9 * 7);
                    BoneMealItem.growCrop(new ItemStack(Items.BONE_MEAL), level, ground);
                    for (BlockPos pos : BlockPos.betweenClosed(ground.offset(-4, 1, -4), ground.offset(4, 1, 4))) {
                        if (ours(level.getBlockState(pos).getBlock())) found++;
                    }
                }
                if (found == 0) throw new AssertionError("bone meal never grew one of them");
            });
        }
        natural(context);
    }

    /** An ordinary world: they must be there without anybody placing them. */
    private static void natural(ClientGameTestContext context) {
        try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).create()) {
            var server = world.getServer();
            server.runCommand("gamemode spectator @a");
            server.runCommand("time set noon");
            BlockPos forest = server.computeOnServer(s -> {
                var hit = s.overworld().findClosestBiome3d(b -> b.is(Biomes.FLOWER_FOREST) || b.is(Biomes.PLAINS),
                        BlockPos.ZERO, 6400, 32, 64);
                if (hit == null) throw new AssertionError("no plains to look at");
                return hit.getFirst();
            });
            context.runOnClient(client -> client.options.renderDistance().set(16));
            BlockPos grown = null;
            // A patch is one in a few dozen chunks, so several stretches of country are looked over.
            for (int step = 0; step < 4 && grown == null; step++) {
                int cx = forest.getX() + step * 400;
                server.runCommand("tp @a " + cx + " 150 " + forest.getZ());
                context.waitTicks(400);
                grown = server.computeOnServer(s -> {
                    var level = s.overworld();
                    int count = 0;
                    int vanilla = 0;
                    int chunks = 0;
                    BlockPos first = null;
                    for (int x = cx - 240; x <= cx + 240; x++) {
                        for (int z = forest.getZ() - 240; z <= forest.getZ() + 240; z++) {
                            if (!level.hasChunk(x >> 4, z >> 4)) continue;
                            if ((x & 15) == 0 && (z & 15) == 0) chunks++;
                            // From the surface down through any canopy.
                            BlockPos.MutableBlockPos at = level.getHeightmapPos(
                                    net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, new BlockPos(x, 0, z)).mutable();
                            for (int down = 0; down < 24; down++, at.move(0, -1, 0)) {
                                var state = level.getBlockState(at);
                                if (state.is(BlockTags.SMALL_FLOWERS)) {
                                    if (ours(state.getBlock())) {
                                        count++;
                                        if (first == null) first = at.immutable();
                                    } else {
                                        vanilla++;
                                    }
                                }
                            }
                        }
                    }
                    System.out.println("FlowerTest: " + count + " of ours, " + vanilla + " vanilla, in " + chunks
                            + " chunks at " + cx + " biome " + level.getBiome(new BlockPos(cx, 70, forest.getZ())).getRegisteredName()
                            + ", one at " + first);
                    return first;
                });
            }
            if (grown == null) throw new AssertionError("none grew by themselves");
            server.runCommand("tp @a " + (grown.getX() + 0.5) + " " + (grown.getY() + 2) + " " + (grown.getZ() - 4) + " 0 30");
            context.waitTicks(60);
            context.takeScreenshot("41_grown");
        }
    }
}
