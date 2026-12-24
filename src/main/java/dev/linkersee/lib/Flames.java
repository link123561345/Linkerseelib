package dev.linkersee.lib;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** A jet of fire from a creature's weapon: particles, and harm to whoever stands in the cone. Server side. */
public final class Flames {
    private Flames() {
    }

    /** One tick of spraying. Damage lands twice a second, so call it every tick. */
    public static void spray(ServerLevel level, LivingEntity source, double range, float damage) {
        Vec3 way = source.getLookAngle();
        Vec3 side = way.cross(new Vec3(0, 1, 0)).normalize().scale(source.getMainArm().name().equals("LEFT") ? -0.28 : 0.28);
        Vec3 nozzle = source.getEyePosition().add(way.scale(0.9)).add(side).add(0, -0.35, 0);
        var random = level.getRandom();
        for (int i = 0; i < 5; i++) {
            Vec3 spread = way.add(random.nextGaussian() * 0.09, random.nextGaussian() * 0.07, random.nextGaussian() * 0.09);
            // A count of zero turns the offset into the particle's velocity.
            level.sendParticles(i < 4 ? ParticleTypes.FLAME : ParticleTypes.SMOKE, nozzle.x, nozzle.y, nozzle.z, 0,
                    spread.x, spread.y, spread.z, range * (0.07 + random.nextDouble() * 0.05));
        }
        if (source.tickCount % 10 != 0) return;
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, source.getBoundingBox().inflate(range))) {
            if (target == source || !target.isAlive() || target.getType() == source.getType()) continue;
            Vec3 to = target.getBoundingBox().getCenter().subtract(source.getEyePosition());
            double distance = to.length();
            if (distance > range || to.normalize().dot(way) < 0.86 || !source.hasLineOfSight(target)) continue;
            if (target.hurtServer(level, level.damageSources().mobAttack(source), damage)) target.igniteForSeconds(2);
        }
    }
}
