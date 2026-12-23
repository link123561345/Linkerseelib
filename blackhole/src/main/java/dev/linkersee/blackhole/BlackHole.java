package dev.linkersee.blackhole;

import com.mojang.math.Transformation;
import dev.linkersee.blackhole.mixin.BlockDisplayAccess;
import dev.linkersee.blackhole.mixin.DisplayAccess;
import dev.linkersee.blackhole.mixin.EntityAccess;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Built from vanilla block displays and particles, so it looks like the game and needs no custom renderer. */
final class BlackHole {
    private static final int COLLAPSE_TICKS = 60;
    private static final int DISK = 56;
    private static final double MAX_SPEED = 0.9;
    private static final Block[] DISK_BLOCKS = {
            Blocks.SHROOMLIGHT, Blocks.OCHRE_FROGLIGHT, Blocks.MAGMA_BLOCK, Blocks.CRYING_OBSIDIAN};

    private final ServerLevel level;
    private final Vec3 centre;
    private final float radius;
    private final int lifetime;
    private final boolean grief;
    private final List<Display.BlockDisplay> core = new ArrayList<>();
    private final List<Display.BlockDisplay> halo = new ArrayList<>();
    private final List<Display.BlockDisplay> disk = new ArrayList<>();
    private int age;

    BlackHole(ServerLevel level, Vec3 centre, float radius, int lifetime, boolean grief) {
        this.level = level;
        this.centre = centre;
        this.radius = radius;
        this.lifetime = lifetime;
        this.grief = grief;
        for (int i = 0; i < 3; i++) core.add(part(block("black_concrete")));
        for (int i = 0; i < 2; i++) halo.add(part(block("purple_stained_glass")));
        for (int i = 0; i < DISK; i++) disk.add(part(DISK_BLOCKS[i % DISK_BLOCKS.length]));
        shape(1);
    }

    /** Returns false once the hole has burst. */
    boolean tick() {
        if (++age >= lifetime) {
            burst();
            return false;
        }
        // 1 while stable, shrinking to 0 during the collapse.
        float left = Math.min(1, (lifetime - age) / (float) COLLAPSE_TICKS);
        if (age % 2 == 0) shape(left);
        pull(1 + (1 - left) * 1.5);
        if (grief && age % 4 == 0 && left == 1) tearBlock();
        if (age % 20 == 1 || left < 1 && age % 8 == 0) {
            sound("hum", radius * 2, 0.7f + (1 - left) * 1.1f);
        }
        double spread = radius * 3 * left;
        level.sendParticles(ParticleTypes.PORTAL, centre.x, centre.y, centre.z, 12, spread / 3, spread / 8, spread / 3, 0.6);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, centre.x, centre.y, centre.z, 3, 0.1, 0.1, 0.1, 0.08);
        return true;
    }

    void remove() {
        core.forEach(Entity::discard);
        halo.forEach(Entity::discard);
        disk.forEach(Entity::discard);
    }

    // Dyed blocks have no single field each, so they are looked up by id.
    private static Block block(String id) {
        return BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(id));
    }

    private Display.BlockDisplay part(Block block) {
        var display = new Display.BlockDisplay(EntityTypes.BLOCK_DISPLAY, level);
        display.setPos(centre);
        ((BlockDisplayAccess) display).blackhole$setBlockState(block.defaultBlockState());
        level.addFreshEntity(display);
        return display;
    }

    /** The client interpolates between updates, so two-tick steps look smooth. */
    private void shape(float left) {
        float squeeze = 0.12f + 0.88f * left * left;
        float pulse = 1 + 0.09f * (float) Math.sin(age * 0.18) + 0.04f * (float) Math.sin(age * 0.47);
        float size = radius * squeeze * pulse;
        float spin = age * (0.03f + (1 - left) * 0.2f);
        for (int i = 0; i < core.size(); i++) {
            // Cubes turned against each other read as a blocky sphere.
            var turn = new Quaternionf().rotationXYZ(i * 0.52f, spin * 0.3f + i * 0.52f, i * 0.52f);
            cube(core.get(i), new Vector3f(), size * 1.25f, turn);
        }
        for (int i = 0; i < halo.size(); i++) {
            var turn = new Quaternionf().rotationXYZ(0.78f * i, -spin, 0.6f);
            cube(halo.get(i), new Vector3f(), size * (1.55f + 0.2f * i) * pulse, turn);
        }
        for (int i = 0; i < disk.size(); i++) {
            float orbit = radius * (1.6f + (i % 4) * 0.45f) * squeeze;
            float angle = i * 2.399f + spin * 3f / (1 + (i % 4) * 0.5f);
            var offset = new Vector3f((float) Math.cos(angle) * orbit, 0, (float) Math.sin(angle) * orbit)
                    .rotateX(0.3f);
            float grain = radius * (0.16f + 0.05f * (i % 3)) * pulse * squeeze;
            cube(disk.get(i), offset, grain, new Quaternionf().rotationY(-angle).rotateLocalX(0.3f));
        }
    }

    private static void cube(Display.BlockDisplay display, Vector3f at, float size, Quaternionf turn) {
        // Block models start at a corner; shift so that rotation happens about the middle.
        var translation = new Vector3f(-size / 2).rotate(turn).add(at);
        var access = (DisplayAccess) display;
        access.blackhole$setDelay(0);
        access.blackhole$setDuration(2);
        access.blackhole$setTransformation(new Transformation(translation, turn, new Vector3f(size), new Quaternionf()));
    }

    private void pull(double boost) {
        double range = radius * 8;
        for (Entity entity : level.getEntities((Entity) null, AABB.ofSize(centre, range * 2, range * 2, range * 2))) {
            if (entity instanceof Display || entity.isSpectator()) continue;
            if (entity instanceof Player player && player.getAbilities().instabuild) continue;
            Vec3 to = centre.subtract(entity.getBoundingBox().getCenter());
            double distance = to.length();
            if (distance > range) continue;
            if (distance < radius * 0.8) {
                swallow(entity);
                continue;
            }
            // The floor on distance avoids a division by zero and runaway force.
            double force = 0.035 * radius * boost / Math.max(distance / radius, 1.0);
            // Players keep enough control to walk away from the outer zone.
            if (entity instanceof Player) force *= 0.55;
            Vec3 motion = entity.getDeltaMovement().add(to.scale(force / distance));
            if (entity instanceof FallingBlockEntity) motion = motion.add(0, 0.04, 0);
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
        remove();
        var random = level.getRandom();
        // Particles with a velocity fade out on their own and leave no entities behind.
        for (int i = 0; i < 500; i++) {
            Vec3 way = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize();
            var type = i % 3 == 0 ? ParticleTypes.END_ROD : i % 3 == 1 ? ParticleTypes.FIREWORK : ParticleTypes.REVERSE_PORTAL;
            level.sendParticles(type, centre.x, centre.y, centre.z, 0, way.x, way.y, way.z,
                    radius * (0.12 + random.nextDouble() * 0.25));
        }
        sound("burst", radius * 3, 1);
    }

    private void sound(String name, float volume, float pitch) {
        var event = SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("blackhole", name));
        level.playSound(null, centre.x, centre.y, centre.z, event, SoundSource.AMBIENT, Math.max(1, volume), pitch);
    }
}
