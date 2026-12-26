package dev.linkersee.blackhole.lab;

import net.minecraft.core.particles.ParticleTypes;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.BlockSetType;

/** Everything the laboratory is made of. */
public final class LabBlocks {
    // Declared first: the blocks below fill them as the class loads.
    private static final List<Item> BLOCK_TAB = new ArrayList<>();
    private static final List<Item> ITEM_TAB = new ArrayList<>();

    public static final Block WALL = block("lab_wall", Block::new, solid());
    public static final Block CRACKED = block("lab_wall_cracked", Block::new, solid());
    public static final Block FLOOR = block("lab_floor", Block::new, solid());
    public static final Block RUSTY = block("rusty_panel", Block::new, solid());
    public static final Block HAZARD = block("hazard", Block::new, solid());
    public static final Block LAMP = block("lab_lamp", Block::new, solid().sound(SoundType.GLASS).lightLevel(s -> 13));
    public static final Block BROKEN_LAMP = block("broken_lamp", SparkingBlock::new,
            solid().sound(SoundType.GLASS).lightLevel(s -> 5));
    public static final Block TERMINAL = block("terminal", TerminalBlock::new,
            solid().strength(-1, 3600000).lightLevel(s -> 8));
    public static final Block SERVER = block("server_rack", ServerRackBlock::new,
            solid().strength(1.2f, 1200).lightLevel(s -> s.getValue(ServerRackBlock.LIT) ? 7 : 0));
    public static final Block CONSOLE = block("old_console", FacingBlock::new, solid());
    public static final Block DESK = block("desk", FacingBlock::new, thin().strength(1).sound(SoundType.WOOD));
    public static final Block TANK = block("tank", Block::new, thin().strength(1).sound(SoundType.GLASS).lightLevel(s -> 6));
    public static final Block CABLE = block("cable_floor", FlatBlock::new, thin().noCollision().strength(0.2f));
    public static final Block PAPERS = block("papers", FlatBlock::new, thin().noCollision().strength(0.1f));
    public static final Block HANGING = block("cable_hanging", HangingBlock::new, thin().noCollision().strength(0.2f));
    public static final Block POSTER = block("poster", PosterBlock::new, thin().noCollision().strength(0.2f));

    public static final Block STAINED = block("lab_wall_stained", Block::new, solid());
    public static final Block STENCIL = block("lab_wall_stencil", Block::new, solid());
    public static final Block STAINED_FLOOR = block("lab_floor_stained", Block::new, solid());
    public static final Block GRATE = block("floor_grate", Block::new, solid());
    public static final Block VENT = block("vent", Block::new, solid());
    public static final Block WARNING_LAMP = block("warning_lamp", AlarmLampBlock::new,
            solid().sound(SoundType.GLASS).lightLevel(s -> s.getValue(AlarmLampBlock.ALARM) ? 15 : 9));
    public static final Block CRATE = block("sample_crate", Block::new, solid().strength(1).sound(SoundType.WOOD));
    public static final Block BROKEN_SCREEN = block("broken_screen", FacingBlock::new, solid());
    public static final Block LOCKER = block("locker", FacingBlock::new, solid());
    public static final Block BARREL = block("toxic_barrel", ShapedBlock.of(2, 0, 2, 14, 16, 14),
            thin().strength(1).sound(SoundType.METAL).lightLevel(s -> 4));
    public static final Block CHAIR = block("chair", ShapedBlock.of(3, 0, 3, 13, 16, 13), thin().strength(0.8f).sound(SoundType.METAL));
    public static final Block PIPE = block("pipe", ShapedBlock.of(4, 8, 0, 12, 16, 16), thin().strength(1).sound(SoundType.METAL));
    public static final Block FUSE_BOX = block("fuse_box", WallBlockFlat::new, thin().noCollision().strength(0.5f));
    public static final Block EXTINGUISHER = block("extinguisher", WallBlockFlat::new, thin().noCollision().strength(0.3f));
    public static final Block SHARDS = block("glass_shards", FlatBlock::new, thin().noCollision().strength(0.1f));
    public static final Block SLUDGE = block("sludge", FlatBlock::new, thin().noCollision().strength(0.1f).lightLevel(s -> 3));

    public static final Block TILE = block("lab_tile", Block::new, solid().sound(SoundType.STONE));
    public static final Block CONCRETE = block("lab_concrete", Block::new, solid().sound(SoundType.STONE));
    public static final Block SCORCHED_WALL = block("scorched_wall", Block::new, solid());
    public static final Block SCORCHED_FLOOR = block("scorched_floor", Block::new, solid());
    public static final Block CASING = block("reactor_casing", Block::new, solid());
    public static final Block ANOMALY = block("anomaly_stone", AmbientBlock.of(ParticleTypes.WITCH, 14, 0.5, 0),
            solid().sound(SoundType.STONE).lightLevel(s -> 4));
    public static final Block CORE = block("reactor_core",
            AmbientBlock.of(ParticleTypes.ELECTRIC_SPARK, 3, 0.6, 0.02), solid().sound(SoundType.GLASS).lightLevel(s -> 14));
    public static final Block EMITTER = block("singularity_emitter",
            AmbientBlock.of(ParticleTypes.REVERSE_PORTAL, 2, 0.35, 0.05), solid().lightLevel(s -> 10));
    public static final Block GLASS = block("reinforced_glass", p -> new TransparentBlock(p) { },
            solid().strength(3, 12).sound(SoundType.GLASS).noOcclusion());
    public static final Block BLAST_DOOR = block("blast_door", p -> new DoorBlock(BlockSetType.COPPER, p) { },
            solid().strength(3, 12).noOcclusion());
    public static final Block BUNK = block("bunk", ShapedBlock.of(0, 0, 0, 16, 9, 16), thin().strength(1).sound(SoundType.WOOD));
    public static final Block SHELF = block("shelf", FacingBlock::new, solid().strength(1.5f).sound(SoundType.WOOD));
    public static final Block VALVE = block("valve_pipe", ShapedBlock.of(3, 3, 0, 13, 13, 16), thin().strength(1).sound(SoundType.METAL));
    public static final Block PLANTER = block("planter", Block::new, solid().strength(1).sound(SoundType.WOOD));
    public static final Block GRATE_FENCE;

    static {
        // The plain building blocks also come as stairs, slabs, fences and trapdoors.
        shapes("lab_wall", WALL);
        shapes("lab_wall_cracked", CRACKED);
        shapes("lab_wall_stained", STAINED);
        shapes("lab_wall_stencil", STENCIL);
        shapes("lab_floor", FLOOR);
        shapes("lab_floor_stained", STAINED_FLOOR);
        shapes("rusty_panel", RUSTY);
        shapes("hazard", HAZARD);
        shapes("vent", VENT);
        shapes("lab_tile", TILE);
        shapes("lab_concrete", CONCRETE);
        shapes("scorched_wall", SCORCHED_WALL);
        shapes("scorched_floor", SCORCHED_FLOOR);
        shapes("reactor_casing", CASING);
        shapes("anomaly_stone", ANOMALY);
        GRATE_FENCE = shapes("floor_grate", GRATE);
    }

    public static final Item ARTIFACT = item("hole_artifact", ArtifactItem::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));

    public static final BlockEntityType<TerminalBlockEntity> TERMINAL_ENTITY = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE, id("terminal"),
            FabricBlockEntityTypeBuilder.<TerminalBlockEntity>create(TerminalBlockEntity::new, TERMINAL).build());

    private LabBlocks() {
    }

    public static void register() {
        // Loads the story's blocks and items in order, before the tabs list them.
        java.util.Objects.requireNonNull(LabGear.BULKHEAD);
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, id("lab_blocks"), FabricCreativeModeTab.builder()
                .title(Component.translatable("itemGroup.blackhole.blocks"))
                .icon(() -> new ItemStack(WALL))
                .displayItems((parameters, output) -> BLOCK_TAB.forEach(output::accept))
                .build());
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, id("lab"), FabricCreativeModeTab.builder()
                .title(Component.translatable("itemGroup.blackhole"))
                .icon(() -> new ItemStack(ARTIFACT))
                .displayItems((parameters, output) -> ITEM_TAB.forEach(output::accept))
                .build());
        LabMobs.register();
        LabGear.register();
        LabStructure.register();
    }

    static Identifier id(String name) {
        return Identifier.fromNamespaceAndPath("blackhole", name);
    }

    private static BlockBehaviour.Properties solid() {
        return BlockBehaviour.Properties.of().strength(2, 6).sound(SoundType.METAL);
    }

    private static BlockBehaviour.Properties thin() {
        return BlockBehaviour.Properties.of().noOcclusion();
    }

    static Block block(String name, Function<BlockBehaviour.Properties, Block> make, BlockBehaviour.Properties properties) {
        var key = ResourceKey.create(Registries.BLOCK, id(name));
        Block block = Registry.register(BuiltInRegistries.BLOCK, key, make.apply(properties.setId(key)));
        BLOCK_TAB.add(register(name, p -> new BlockItem(block, p.useBlockDescriptionPrefix()), new Item.Properties()));
        return block;
    }

    /** Returns the fence. */
    private static Block shapes(String name, Block base) {
        // Anonymous subclasses: some of these constructors are not public.
        block(name + "_stairs", p -> new StairBlock(base.defaultBlockState(), p) { }, solid());
        block(name + "_slab", SlabBlock::new, solid());
        Block fence = block(name + "_fence", FenceBlock::new, solid());
        // Copper's set type: sounds like metal and, unlike iron, opens by hand.
        block(name + "_trapdoor", p -> new TrapDoorBlock(BlockSetType.COPPER, p) { }, solid().noOcclusion());
        return fence;
    }

    static Item item(String name, Function<Item.Properties, Item> make, Item.Properties properties) {
        Item item = register(name, make, properties);
        ITEM_TAB.add(item);
        return item;
    }

    private static Item register(String name, Function<Item.Properties, Item> make, Item.Properties properties) {
        var key = ResourceKey.create(Registries.ITEM, id(name));
        return Registry.register(BuiltInRegistries.ITEM, key, make.apply(properties.setId(key)));
    }
}
