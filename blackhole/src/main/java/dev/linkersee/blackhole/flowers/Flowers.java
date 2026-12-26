package dev.linkersee.blackhole.flowers;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.registry.FlammableBlockRegistry;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FlowerBlock;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;

/**
 * Twenty small flowers that behave like the vanilla ones: they grow in the world and from bone meal, go into pots,
 * stew, dye and compost, and bees visit them. Worlds made before 7.2 knew them as {@code moreflowers:*}.
 */
public final class Flowers {
    private static final List<Item> ITEMS = new ArrayList<>();

    private Flowers() {
    }

    public static void register() {
        flower("lavender", MobEffects.REGENERATION);
        flower("hyacinth", MobEffects.WATER_BREATHING);
        flower("crimson_rose", MobEffects.STRENGTH);
        flower("golden_marigold", MobEffects.SATURATION);
        flower("white_camellia", MobEffects.RESISTANCE);
        flower("sky_forget_me_not", MobEffects.SLOW_FALLING);
        flower("violet_iris", MobEffects.NIGHT_VISION);
        flower("pink_hibiscus", MobEffects.SPEED);
        flower("amber_chrysanthemum", MobEffects.FIRE_RESISTANCE);
        flower("midnight_orchid", MobEffects.INVISIBILITY);
        flower("snowdrop", MobEffects.SLOWNESS);
        flower("buttercup", MobEffects.HASTE);
        flower("magenta_cosmos", MobEffects.JUMP_BOOST);
        flower("cyan_delphinium", MobEffects.POISON);
        flower("coral_anemone", MobEffects.WEAKNESS);
        flower("emerald_bell", MobEffects.LUCK);
        flower("black_dahlia", MobEffects.BLINDNESS);
        flower("peach_tulip", MobEffects.ABSORPTION);
        flower("silver_edelweiss", MobEffects.HEALTH_BOOST);
        flower("sunburst_zinnia", MobEffects.GLOWING);

        // Old worlds are carried over, unless a mod that really is called moreflowers owns those names.
        if (!net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("moreflowers")) {
            for (Item item : ITEMS) {
                String name = BuiltInRegistries.ITEM.getKey(item).getPath();
                BuiltInRegistries.ITEM.addAlias(old(name), id(name));
                BuiltInRegistries.BLOCK.addAlias(old(name), id(name));
                BuiltInRegistries.BLOCK.addAlias(old("potted_" + name), id("potted_" + name));
            }
        }

        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.NATURAL_BLOCKS).register(
                output -> output.insertAfter(Items.LILY_OF_THE_VALLEY, ITEMS.toArray(Item[]::new)));

        grow("plains", Biomes.PLAINS, Biomes.SUNFLOWER_PLAINS, Biomes.MEADOW);
        grow("forest", Biomes.FOREST, Biomes.BIRCH_FOREST, Biomes.OLD_GROWTH_BIRCH_FOREST, Biomes.DARK_FOREST);
        grow("flower_forest", Biomes.FLOWER_FOREST);
        grow("taiga", Biomes.TAIGA, Biomes.OLD_GROWTH_PINE_TAIGA, Biomes.OLD_GROWTH_SPRUCE_TAIGA,
                Biomes.WINDSWEPT_FOREST);
        grow("wet", Biomes.SWAMP, Biomes.MANGROVE_SWAMP, Biomes.JUNGLE, Biomes.SPARSE_JUNGLE, Biomes.BAMBOO_JUNGLE);
        grow("warm", Biomes.SAVANNA, Biomes.SAVANNA_PLATEAU, Biomes.WINDSWEPT_SAVANNA, Biomes.CHERRY_GROVE);
        grow("cold", Biomes.SNOWY_PLAINS, Biomes.SNOWY_TAIGA, Biomes.GROVE, Biomes.MEADOW, Biomes.WINDSWEPT_HILLS);
    }

    @SafeVarargs
    private static void grow(String group, ResourceKey<Biome>... biomes) {
        ResourceKey<PlacedFeature> feature = ResourceKey.create(Registries.PLACED_FEATURE, id("flowers_" + group));
        BiomeModifications.addFeature(BiomeSelectors.includeByKey(biomes), GenerationStep.Decoration.VEGETAL_DECORATION,
                feature);
    }

    private static void flower(String name, Holder<MobEffect> stew) {
        Block flower = block(name, p -> new FlowerBlock(stew, 6, p) { }, plant().offsetType(BlockBehaviour.OffsetType.XZ));
        block("potted_" + name, p -> new FlowerPotBlock(flower, p) { },
                BlockBehaviour.Properties.of().instabreak().noOcclusion().pushReaction(PushReaction.POPPED));
        var key = ResourceKey.create(Registries.ITEM, id(name));
        ITEMS.add(Registry.register(BuiltInRegistries.ITEM, key, new BlockItem(flower,
                new Item.Properties().setId(key).useBlockDescriptionPrefix()
                        .compostable(ContextIntProviders.COMPOSTABLE_MEDIUM))));
        FlammableBlockRegistry.getDefaultInstance().add(flower, 60, 100);
    }

    private static BlockBehaviour.Properties plant() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).noCollision().instabreak()
                .sound(SoundType.GRASS).pushReaction(PushReaction.POPPED);
    }

    private static Block block(String name, java.util.function.Function<BlockBehaviour.Properties, Block> make,
            BlockBehaviour.Properties properties) {
        var key = ResourceKey.create(Registries.BLOCK, id(name));
        return Registry.register(BuiltInRegistries.BLOCK, key, make.apply(properties.setId(key)));
    }

    private static Identifier id(String name) {
        return Identifier.fromNamespaceAndPath("blackhole", name);
    }

    private static Identifier old(String name) {
        return Identifier.fromNamespaceAndPath("moreflowers", name);
    }
}
