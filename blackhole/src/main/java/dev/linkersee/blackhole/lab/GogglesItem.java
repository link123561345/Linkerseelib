package dev.linkersee.blackhole.lab;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** The head scientist's goggles. Worn, they let the dark be seen through; they never wear out. */
final class GogglesItem extends Item {
    // Vanilla night vision starts to flicker below 200 ticks, so it is topped up before that.
    private static final int LAST = 260;
    private static final int RENEW = 220;

    GogglesItem(Properties properties) {
        super(properties);
    }

    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity entity, EquipmentSlot slot) {
        if (!(entity instanceof LivingEntity wearer)) return;
        var sight = wearer.getEffect(MobEffects.NIGHT_VISION);
        if (slot == EquipmentSlot.HEAD) {
            if (sight == null || sight.getDuration() < RENEW) {
                wearer.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, LAST, 0, true, false, true));
            }
        } else if (sight != null && sight.isAmbient() && sight.getDuration() <= LAST
                && wearer.getItemBySlot(EquipmentSlot.HEAD).getItem() != this) {
            // Taken off: what they gave goes with them.
            wearer.removeEffect(MobEffects.NIGHT_VISION);
        }
    }
}
