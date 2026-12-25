package dev.linkersee.lib;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** The harm a jet of fire does to whoever stands in its cone. Server side; {@link FlameRenderer} draws the fire. */
public final class Flames {
    private Flames() {
    }

    /** One tick of spraying. Damage lands twice a second, so call it every tick. */
    public static void spray(ServerLevel level, LivingEntity source, double range, float damage) {
        Vec3 way = source.getLookAngle();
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
