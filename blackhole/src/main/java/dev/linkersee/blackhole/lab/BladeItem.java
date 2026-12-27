package dev.linkersee.blackhole.lab;

import dev.linkersee.lib.Velocity;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** A blow drags the other monsters around towards the one that was struck. */
final class BladeItem extends TipItem {
    BladeItem(Properties properties) {
        super(properties);
    }

    @Override
    public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        super.hurtEnemy(stack, target, attacker);
        if (!(target.level() instanceof ServerLevel level)) return;
        for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(4),
                e -> e != target && e != attacker && e.isAlive() && e instanceof Enemy)) {
            Vec3 to = target.position().subtract(other.position()).multiply(1, 0, 1);
            other.setDeltaMovement(to.normalize().scale(Math.min(0.7, to.length() * 0.25)).add(0, 0.2, 0));
            Velocity.changed(other);
        }
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, target.getX(), target.getY(0.5), target.getZ(),
                16, 0.2, 0.3, 0.2, 0.3);
    }
}
