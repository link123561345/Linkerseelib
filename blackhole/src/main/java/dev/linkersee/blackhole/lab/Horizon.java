package dev.linkersee.blackhole.lab;

import dev.linkersee.lib.Velocity;
import java.util.Map;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.phys.Vec3;

/** The horizon set, and the things gear made of the other side does while worn or held. */
public final class Horizon {
    private static final TagKey<Item> REPAIRS = TagKey.create(Registries.ITEM, LabBlocks.id("repairs_horizon"));
    private static final ArmorMaterial ARMOUR = new ArmorMaterial(40,
            Map.of(ArmorType.HELMET, 3, ArmorType.CHESTPLATE, 8, ArmorType.LEGGINGS, 6, ArmorType.BOOTS, 3),
            18, SoundEvents.ARMOR_EQUIP_NETHERITE, 2.5f, 0.1f, REPAIRS,
            ResourceKey.create(EquipmentAssets.ROOT_ID, LabBlocks.id("horizon")));
    private static final ToolMaterial TOOL =
            new ToolMaterial(BlockTags.INCORRECT_FOR_DIAMOND_TOOL, 2000, 9, 3, 18, REPAIRS);

    public static final Item HELMET = armour("horizon_helmet", ArmorType.HELMET);
    public static final Item CHESTPLATE = armour("horizon_chestplate", ArmorType.CHESTPLATE);
    public static final Item LEGGINGS = armour("horizon_leggings", ArmorType.LEGGINGS);
    public static final Item BOOTS = armour("horizon_boots", ArmorType.BOOTS);
    public static final Item BLADE = LabBlocks.item("horizon_blade", BladeItem::new,
            new Item.Properties().sword(TOOL, 3, -2.4f).rarity(Rarity.RARE).fireResistant());
    public static final Item PICKAXE = LabBlocks.item("horizon_pickaxe", TipItem::new,
            new Item.Properties().pickaxe(TOOL, 1, -2.8f).rarity(Rarity.RARE).fireResistant());

    private Horizon() {
    }

    private static Item armour(String name, ArmorType type) {
        return LabBlocks.item(name, TipItem::new,
                new Item.Properties().humanoidArmor(ARMOUR, type).rarity(Rarity.RARE).fireResistant());
    }

    /** All four pieces: holes cannot take the wearer, radiation stays out, falls do no harm. */
    public static boolean full(Entity entity) {
        return entity instanceof LivingEntity living
                && living.getItemBySlot(EquipmentSlot.HEAD).is(HELMET)
                && living.getItemBySlot(EquipmentSlot.CHEST).is(CHESTPLATE)
                && living.getItemBySlot(EquipmentSlot.LEGS).is(LEGGINGS)
                && living.getItemBySlot(EquipmentSlot.FEET).is(BOOTS);
    }

    static void register() {
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !source.is(DamageTypeTags.IS_FALL)
                || !full(entity) && !entity.getMainHandItem().is(LabBlocks.ARTIFACT)
                && !entity.getOffhandItem().is(LabBlocks.ARTIFACT));
        ServerTickEvents.END_LEVEL_TICK.register(Horizon::attract);
    }

    /** The artifact in the off hand, or the pickaxe in the main one, draws loose things in. Crouching stops it. */
    private static void attract(ServerLevel level) {
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator() || !player.isAlive() || player.isCrouching()) continue;
            double reach = player.getOffhandItem().is(LabBlocks.ARTIFACT) ? 8
                    : player.getMainHandItem().is(PICKAXE) ? 5 : 0;
            if (reach == 0) continue;
            Vec3 to = player.position().add(0, 0.6, 0);
            for (Entity loose : level.getEntities((Entity) null, player.getBoundingBox().inflate(reach),
                    e -> e instanceof ExperienceOrb || e instanceof ItemEntity item && !item.hasPickUpDelay()
                            && fits(player, item.getItem()))) {
                Vec3 way = to.subtract(loose.position());
                loose.setDeltaMovement(way.normalize().scale(Math.min(0.6, way.length())));
                Velocity.changed(loose);
            }
        }
    }

    /** What has no room would only hang about its owner's knees. */
    private static boolean fits(ServerPlayer player, ItemStack stack) {
        var inventory = player.getInventory();
        return inventory.getFreeSlot() >= 0 || inventory.getSlotWithRemainingSpace(stack) >= 0;
    }
}
