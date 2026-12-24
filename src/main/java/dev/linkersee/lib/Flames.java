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
        // The fire itself is drawn by FlameRenderer; these are only its smoke and stray embers.
        if (random.nextInt(3) == 0) {
            Vec3 tip = nozzle.add(way.scale(range * (0.65 + random.nextDouble() * 0.3)));
            level.sendParticles(random.nextInt(4) == 0 ? ParticleTypes.SMALL_FLAME : ParticleTypes.SMOKE,
                    tip.x, tip.y, tip.z, 1, 0.25, 0.2, 0.25, 0.01);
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
