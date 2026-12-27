package dev.linkersee.blackhole.lab;

import java.util.function.Function;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** What the story of the laboratory is told and survived with. */
public final class LabGear {
    public static final Block BULKHEAD = LabBlocks.block("bulkhead", BulkheadBlock::new,
            BlockBehaviour.Properties.of().strength(-1, 3600000).sound(SoundType.METAL));
    public static final Block NOTE = LabBlocks.block("lab_note", NoteBlock::paper,
            BlockBehaviour.Properties.of().noOcclusion().noCollision().strength(0.3f));
    public static final Block RECORDER = LabBlocks.block("tape_recorder", NoteBlock::recorder,
            BlockBehaviour.Properties.of().noOcclusion().strength(0.6f).sound(SoundType.METAL));
    public static final Block DECON = LabBlocks.block("decon_pad", Block::new,
            BlockBehaviour.Properties.of().strength(2, 6).sound(SoundType.METAL).lightLevel(s -> 8));

    public static final BlockEntityType<LabData> DATA = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
            LabBlocks.id("data"),
            FabricBlockEntityTypeBuilder.<LabData>create(LabData::new, BULKHEAD, NOTE, RECORDER).build());

    public static final Item BLUE_CARD = item("keycard_blue", Item::new, new Item.Properties().stacksTo(1));
    public static final Item YELLOW_CARD = item("keycard_yellow", Item::new, new Item.Properties().stacksTo(1));
    public static final Item RED_CARD = item("keycard_red", Item::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.RARE).fireResistant());
    public static final Item MYSTERY_STONE = item("mystery_stone", Item::new, new Item.Properties().rarity(Rarity.UNCOMMON));
    public static final Item DEACTIVATOR = item("deactivator", DeactivatorItem::new, new Item.Properties().stacksTo(16));
    public static final Item SUIT = item("hazmat_suit", Item::new, new Item.Properties().stacksTo(1)
            .component(DataComponents.EQUIPPABLE, worn(EquipmentSlot.CHEST, "hazmat")));
    public static final Item GOGGLES = item("goggles", GogglesItem::new, new Item.Properties().stacksTo(1)
            .rarity(Rarity.EPIC).fireResistant()
            .component(DataComponents.UNBREAKABLE, Unit.INSTANCE)
            .component(DataComponents.EQUIPPABLE, worn(EquipmentSlot.HEAD, "goggles")));

    public static final Item GEIGER = item("geiger_counter", TipItem::new, new Item.Properties().stacksTo(1));
    public static final Item SHARD = item("horizon_shard", TipItem::new, new Item.Properties().rarity(Rarity.UNCOMMON));
    public static final Item GRENADE = item("singularity_grenade", GrenadeItem::new,
            new Item.Properties().stacksTo(16).rarity(Rarity.RARE));

    public static final SoundEvent SIREN = sound("siren");
    public static final SoundEvent TAPE_SOUND = sound("tape");

    private LabGear() {
    }

    static void register() {
        sound("whisper");
        Contamination.register();
        Singularities.register();
        Horizon.register();
        LabStory.register();
    }

    static Item card(BulkheadBlock.Lock lock) {
        return switch (lock) {
            case BLUE -> BLUE_CARD;
            case YELLOW -> YELLOW_CARD;
            default -> RED_CARD;
        };
    }

    private static Equippable worn(EquipmentSlot slot, String look) {
        return Equippable.builder(slot).setAsset(net.minecraft.resources.ResourceKey.create(EquipmentAssets.ROOT_ID,
                LabBlocks.id(look))).build();
    }

    private static Item item(String name, Function<Item.Properties, Item> make, Item.Properties properties) {
        return LabBlocks.item(name, make, properties);
    }

    private static SoundEvent sound(String name) {
        return Registry.register(BuiltInRegistries.SOUND_EVENT, LabBlocks.id(name),
                SoundEvent.createVariableRangeEvent(LabBlocks.id(name)));
    }
}
