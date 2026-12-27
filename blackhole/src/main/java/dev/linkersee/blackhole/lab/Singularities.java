package dev.linkersee.blackhole.lab;

import dev.linkersee.blackhole.BlackHoleMod;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * Singularities in flight. They are not entities: nothing can pick one up, a hopper cannot take it, and none
 * outlives the session.
 */
final class Singularities {
    private static final int FUSE = 30;
    private static final List<Flight> FLYING = new ArrayList<>();

    private static final class Flight {
        private final ServerLevel level;
        private final float radius;
        private final int lifetime;
        private final boolean answers;
        private Vec3 pos;
        private Vec3 velocity;
        private int age;

        private Flight(ServerLevel level, Vec3 pos, Vec3 velocity, float radius, int lifetime, boolean answers) {
            this.answers = answers;
            this.level = level;
            this.pos = pos;
            this.velocity = velocity;
            this.radius = radius;
            this.lifetime = lifetime;
        }

        /** Returns false once the hole has opened, or could not. */
        private boolean tick() {
            velocity = velocity.add(0, -0.04, 0);
            Vec3 next = pos.add(velocity);
            var hit = level.clip(new ClipContext(pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
                    CollisionContext.empty()));
            boolean landed = hit.getType() != HitResult.Type.MISS;
            pos = landed ? hit.getLocation().subtract(velocity.normalize().scale(0.3)) : next;
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, pos.x, pos.y, pos.z, 8, 0.05, 0.05, 0.05, 0.02);
            level.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y, pos.z, 1, 0, 0, 0, 0);
            if (!landed && ++age < FUSE) return true;
            // Lifted clear of the ground it came down on, unless there is a ceiling in the way.
            Vec3 centre = pos.add(0, 1.2, 0);
            if (!level.getBlockState(BlockPos.containing(centre)).getCollisionShape(level, BlockPos.containing(centre))
                    .isEmpty()) centre = pos;
            if (!BlackHoleMod.spawn(level, centre, radius, lifetime, false)) {
                level.playSound(null, BlockPos.containing(pos), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 1, 0.7f);
            } else if (answers && level.getRandom().nextBoolean()) {
                answer(level, BlockPos.containing(pos));
            }
            return false;
        }
    }

    private Singularities() {
    }

    /** Something steps through beside the hole: the one source of shards that never runs out. */
    private static void answer(ServerLevel level, BlockPos near) {
        var random = level.getRandom();
        for (int attempt = 0; attempt < 8; attempt++) {
            BlockPos at = near.offset(random.nextInt(9) - 4, random.nextInt(3) - 1, random.nextInt(9) - 4);
            if (level.getBlockState(at.below()).getCollisionShape(level, at.below()).isEmpty()) continue;
            if (!level.noCollision(LabMobs.ECHO.getDimensions().makeBoundingBox(Vec3.atBottomCenterOf(at)))) continue;
            LabMobs.spawn(level, LabMobs.ECHO, at);
            return;
        }
    }

    static void register() {
        ServerTickEvents.END_LEVEL_TICK.register(level ->
                FLYING.removeIf(flight -> flight.level == level && !flight.tick()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> FLYING.clear());
    }

    static void launch(ServerLevel level, Player player, float radius, int lifetime, boolean answers) {
        Vec3 look = player.getViewVector(1);
        FLYING.add(new Flight(level, player.getEyePosition().add(look.scale(0.6)), look.scale(1.1).add(0, 0.12, 0),
                radius, lifetime, answers));
        level.playSound(null, player.blockPosition(), SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 1, 0.6f);
    }
}
