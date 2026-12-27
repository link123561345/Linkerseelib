package dev.linkersee.blackhole;

import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.EntityType;
import net.minecraft.tags.TagKey;
import net.minecraft.resources.Identifier;
import net.minecraft.core.registries.Registries;
import dev.linkersee.blackhole.lab.Horizon;
import dev.linkersee.blackhole.lab.Sanitar;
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
    /** Entity types that packs and other mods want holes to leave alone. */
    private static final TagKey<EntityType<?>> IMMUNE =
            TagKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath("blackhole", "immune"));
    private static final double MAX_SPEED = 0.9;
    /** Roughly the plane of the accretion disk as it is drawn. */
    private static final Vec3 DISK_NORMAL = new Vec3(0.14, 1, 0.09).normalize();

    final ServerLevel level;
    private final int id;
    private final Vec3 centre;
    private final float radius;
    private final int lifetime;
    private final boolean grief;
    private int age;
    /** A hole that is only there to be looked at. */
    boolean harmless;
    /** How far across the ground it is told to clients. */
    private double seenFrom = Double.MAX_VALUE;

    BlackHole(int id, ServerLevel level, Vec3 centre, float radius, int lifetime, boolean grief) {
        this.id = id;
        this.level = level;
        this.centre = centre;
        this.radius = radius;
        this.lifetime = lifetime;
        this.grief = grief;
        sync(lifetime);
    }

    void seenOnlyWithin(double range) {
        seenFrom = range;
        // Takes it back from the far clients that heard of it as it formed.
        for (ServerPlayer player : PlayerLookup.level(level)) {
            if (far(player) && ServerPlayNetworking.canSend(player, HoleSync.TYPE)) {
                ServerPlayNetworking.send(player, new HoleSync(id, 0, 0, 0, 0, 0, 0));
            }
        }
    }

    private boolean far(ServerPlayer player) {
        return Math.hypot(player.getX() - centre.x, player.getZ() - centre.z) > seenFrom;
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
        if (!harmless) pull(formed * (1 + (1 - left) * 1.5));
        if (grief && age % 4 == 0 && age > 40 && left == 1) tearBlock();
        return true;
    }

    boolean isNear(ServerLevel world, BlockPos pos, int reach) {
        return world == level && centre.distanceTo(Vec3.atCenterOf(pos)) < reach;
    }

    void remove() {
        sync(0);
    }

    private void sync(int life) {
        var payload = new HoleSync(id, centre.x, centre.y, centre.z, radius, age, life);
        for (ServerPlayer player : PlayerLookup.level(level)) {
            if (!far(player) && ServerPlayNetworking.canSend(player, HoleSync.TYPE)) ServerPlayNetworking.send(player, payload);
        }
    }

    private void pull(double boost) {
        double range = radius * 8;
        for (Entity entity : level.getEntities((Entity) null, AABB.ofSize(centre, range * 2, range * 2, range * 2))) {
            // The suits are weighted: the staff worked next to these for years.
            if (entity instanceof Sanitar || Horizon.full(entity) || !movable(entity)) continue;
            if (entity instanceof Player player && player.getAbilities().instabuild) continue;
            Vec3 to = centre.subtract(entity.getBoundingBox().getCenter());
            double distance = to.length();
            if (distance > range) continue;
            if (Math.sqrt(entity.getBoundingBox().distanceToSqr(centre)) < radius * 0.9) {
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
            dev.linkersee.lib.Velocity.changed(entity);
        }
    }

    /**
     * What a hole may take. Holograms, markers, item frames, armour stands and anything marked invulnerable are
     * often the working parts of other mods, so they are left where they are.
     */
    private static boolean movable(Entity entity) {
        if (entity.isSpectator() || entity.isInvulnerable() || entity instanceof ArmorStand || entity.is(IMMUNE)) return false;
        return loose(entity) || entity instanceof LivingEntity || entity.isPushable();
    }

    private static boolean loose(Entity entity) {
        return entity instanceof ItemEntity || entity instanceof ExperienceOrb || entity instanceof FallingBlockEntity
                || entity instanceof PrimedTnt || entity instanceof Projectile;
    }

    private void swallow(Entity entity) {
        if (entity instanceof LivingEntity living) {
            if (age % 10 == 0) living.hurtServer(level, level.damageSources().magic(), 4);
            living.setDeltaMovement(living.getDeltaMovement().scale(0.5));
            dev.linkersee.lib.Velocity.changed(living);
        } else if (entity instanceof ItemEntity) {
            // Held by the horizon until it bursts: a dead player's things and the keys are never destroyed.
            entity.setDeltaMovement(entity.getDeltaMovement().scale(0.5));
        } else if (loose(entity)) {
            entity.discard();
        } else {
            // Boats and carts may carry someone's things: held, never destroyed.
            entity.setDeltaMovement(entity.getDeltaMovement().scale(0.5));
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
        for (int i = 0; i < 48; i++) {
            Vec3 way = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize();
            level.sendParticles(ParticleTypes.END_ROD, centre.x, centre.y, centre.z, 0, way.x, way.y, way.z,
                    radius * (0.12 + random.nextDouble() * 0.25));
        }
    }
}
