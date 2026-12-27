package dev.linkersee.blackhole.lab;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.ServerLevelAccessor;

/** The staff and their weapon. They never spawn by themselves: only the laboratory puts them in the world. */
public final class LabMobs {
    public static final EntityType<Sanitar> SANITAR = type("sanitar", false);
    public static final EntityType<Sanitar> BURNER = type("sanitar_burner", true);

    public static final EntityType<Sanitar> SCIENTIST = type("head_scientist", true);

    public static final EntityType<Echo> ECHO = echo();

    public static final Item INCINERATOR = LabBlocks.item("incinerator", IncineratorItem::new,
            new Item.Properties().durability(IncineratorItem.TANK).rarity(Rarity.RARE));
    public static final Item CANISTER = LabBlocks.item("gas_canister", CanisterItem::new,
            new Item.Properties().stacksTo(16));

    private LabMobs() {
    }

    static void register() {
        FabricDefaultAttributeRegistry.register(SANITAR, Sanitar.attributes(20, 0.27));
        FabricDefaultAttributeRegistry.register(BURNER, Sanitar.attributes(26, 0.23));
        FabricDefaultAttributeRegistry.register(SCIENTIST, Sanitar.attributes(240, 0.27)
                .add(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE, 7)
                .add(net.minecraft.world.entity.ai.attributes.Attributes.FOLLOW_RANGE, 40)
                .add(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE, 0.8)
                .add(net.minecraft.world.entity.ai.attributes.Attributes.SCALE, 1.25));
        FabricDefaultAttributeRegistry.register(ECHO, Echo.attributes());
        LabBlocks.item("echo_spawn_egg", p -> new StaffEgg(p, "echo"), new Item.Properties().spawnEgg(ECHO));
        LabBlocks.item("head_scientist_spawn_egg", p -> new StaffEgg(p, "head_scientist"),
                new Item.Properties().spawnEgg(SCIENTIST));
        LabBlocks.item("sanitar_spawn_egg", p -> new StaffEgg(p, "sanitar"), new Item.Properties().spawnEgg(SANITAR));
        LabBlocks.item("sanitar_burner_spawn_egg", p -> new StaffEgg(p, "sanitar_burner"),
                new Item.Properties().spawnEgg(BURNER));
    }

    static void spawn(ServerLevelAccessor level, EntityType<? extends Mob> type, BlockPos pos) {
        Mob mob = type.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
        // Peaceful worlds get none.
        if (mob == null) return;
        mob.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, (pos.getX() * 73 + pos.getZ() * 31) % 360, 0);
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.STRUCTURE, null);
        mob.setPersistenceRequired();
        level.addFreshEntityWithPassengers(mob);
    }

    private static EntityType<Echo> echo() {
        var key = ResourceKey.create(Registries.ENTITY_TYPE, LabBlocks.id("echo"));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, EntityType.Builder.<Echo>of(Echo::new,
                MobCategory.MONSTER).sized(0.6f, 2.3f).eyeHeight(2.05f).clientTrackingRange(8).notInPeaceful()
                .noLootTable().build(key));
    }

    private static EntityType<Sanitar> type(String name, boolean fireproof) {
        var key = ResourceKey.create(Registries.ENTITY_TYPE, LabBlocks.id(name));
        EntityType.Builder<Sanitar> builder = EntityType.Builder.<Sanitar>of(Sanitar::new, MobCategory.MONSTER)
                .sized(0.6f, 1.95f).eyeHeight(1.74f).clientTrackingRange(8).notInPeaceful().noLootTable();
        if (fireproof) builder.fireImmune();
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
    }
}
