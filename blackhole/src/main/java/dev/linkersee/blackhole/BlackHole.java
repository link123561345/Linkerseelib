package dev.linkersee.blackhole;

import dev.linkersee.blackhole.mixin.EntityAccess;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The physical half of a hole. Everything you see and hear is made by the client. */
final class BlackHole {
    static final int COLLAPSE_TICKS = 60;
    private static final double MAX_SPEED = 0.9;
    /** The plane of the accretion disk; the shader uses the same one. */
    private static final Vec3 DISK_NORMAL = new Vec3(0.14, 1, 0.09).normalize();

    final ServerLevel level;
    private final int id;
    private final Vec3 centre;
    private final float radius;
    private final int lifetime;
    private final boolean grief;
    private int age;

    BlackHole(int id, ServerLevel level, Vec3 centre, float radius, int lifetime, boolean grief) {
        this.id = id;
        this.level = level;
        this.centre = centre;
        this.radius = radius;
        this.lifetime = lifetime;
        this.grief = grief;
        sync(lifetime);
    }

    /** Returns false once the hole has burst. */
    boolean tick() {
        if (++age >= lifetime) {
            sync(lifetime);
            burst();
            return false;
        }
        if (age % 10 == 0) sync(lifetime);
        // 1 while stable, shrinking to 0 during the collapse.
        float left = Math.min(1, (lifetime - age) / (float) COLLAPSE_TICKS);
        // Nothing is pulled in before the hole has formed.
        float formed = Math.min(1, age / 40f);
        pull(formed * (1 + (1 - left) * 1.5));
        if (grief && age % 4 == 0 && age > 40 && left == 1) tearBlock();
        if (age > 30 && left > 0.3f) {
            double spread = radius * 3 * left;
            level.sendParticles(ParticleTypes.PORTAL, centre.x, centre.y, centre.z, 6, spread / 3, spread / 8, spread / 3, 0.6);
        }
        return true;
    }

    void remove() {
        sync(0);
    }

    private void sync(int life) {
        var payload = new HoleSync(id, centre.x, centre.y, centre.z, radius, age, life);
        for (ServerPlayer player : PlayerLookup.level(level)) {
            if (ServerPlayNetworking.canSend(player, HoleSync.TYPE)) ServerPlayNetworking.send(player, payload);
        }
    }

    private void pull(double boost) {
        double range = radius * 8;
        for (Entity entity : level.getEntities((Entity) null, AABB.ofSize(centre, range * 2, range * 2, range * 2))) {
            if (entity.isSpectator()) continue;
            if (entity instanceof Player player && player.getAbilities().instabuild) continue;
            Vec3 to = centre.subtract(entity.getBoundingBox().getCenter());
            double distance = to.length();
            if (distance > range) continue;
            if (distance < radius * 1.2) {
                swallow(entity);
                continue;
            }
            // The floor on distance avoids a division by zero and runaway force.
            double force = 0.035 * radius * boost / Math.max(distance / radius, 1.0);
            // Players keep enough control to walk away from the outer zone.
            if (entity instanceof Player) force *= 0.55;
            Vec3 motion = entity.getDeltaMovement().add(to.scale(force / distance));
            if (entity instanceof FallingBlockEntity) {
                // Debris circles in the same direction as the disk before it falls in.
                motion = motion.add(DISK_NORMAL.cross(to).normalize().scale(-0.05)).add(0, 0.04, 0);
            }
            if (motion.length() > MAX_SPEED) motion = motion.normalize().scale(MAX_SPEED);
            entity.setDeltaMovement(motion);
            ((EntityAccess) entity).blackhole$markHurt();
        }
    }

    private void swallow(Entity entity) {
        if (entity instanceof LivingEntity living) {
            if (age % 10 == 0) living.hurtServer(level, level.damageSources().magic(), 4);
            living.setDeltaMovement(living.getDeltaMovement().scale(0.5));
            ((EntityAccess) living).blackhole$markHurt();
        } else {
            entity.discard();
        }
    }

    /** Only loose terrain: nothing with contents, nothing unbreakable, no fluids. */
    private void tearBlock() {
        var random = level.getRandom();
        int reach = (int) Math.ceil(radius * 4);
        for (int attempt = 0; attempt < 12; attempt++) {
            BlockPos pos = BlockPos.containing(centre).offset(random.nextInt(reach * 2 + 1) - reach,
                    random.nextInt(reach * 2 + 1) - reach, random.nextInt(reach * 2 + 1) - reach);
            BlockState state = level.getBlockState(pos);
            if (state.isAir() || !level.getBlockState(pos.above()).isAir() || state.hasBlockEntity()
                    || !state.getFluidState().isEmpty() || state.getDestroySpeed(level, pos) < 0
                    || state.getDestroySpeed(level, pos) > 5) continue;
            var block = FallingBlockEntity.fall(level, pos, state);
            block.disableDrop();
            return;
        }
    }

    private void burst() {
        var random = level.getRandom();
        // Particles with a velocity fade out on their own and leave no entities behind.
        for (int i = 0; i < 200; i++) {
            Vec3 way = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize();
            var type = i % 2 == 0 ? ParticleTypes.END_ROD : ParticleTypes.FIREWORK;
            level.sendParticles(type, centre.x, centre.y, centre.z, 0, way.x, way.y, way.z,
                    radius * (0.12 + random.nextDouble() * 0.25));
        }
    }
}
