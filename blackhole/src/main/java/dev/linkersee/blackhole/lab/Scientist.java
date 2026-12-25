package dev.linkersee.blackhole.lab;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** What the head scientist can do besides hitting: put the lights out, and fold the space between him and you. */
final class Scientist {
    private static final int DARK_EVERY = 300;
    private static final int DARK_TICKS = 140;
    private static final int FOLD_EVERY = 130;

    private static final Map<Sanitar, ServerBossEvent> BARS = new WeakHashMap<>();

    private final Sanitar self;
    private final List<BlockPos> dark = new ArrayList<>();
    private int age;
    private int relight;

    Scientist(Sanitar self) {
        this.self = self;
    }

    static ServerBossEvent bar(Sanitar self) {
        return BARS.computeIfAbsent(self, s -> new ServerBossEvent(java.util.UUID.randomUUID(),
                Component.translatable("entity.blackhole.head_scientist"), BossEvent.BossBarColor.PURPLE,
                BossEvent.BossBarOverlay.PROGRESS));
    }

    void tick(ServerLevel level) {
        age++;
        var bar = bar(self);
        bar.setProgress(self.getHealth() / self.getMaxHealth());
        if (self.isDeadOrDying()) bar.removeAllPlayers();
        if (relight > 0 && --relight == 0) light(level);
        LivingEntity target = self.getTarget();
        if (target == null || !target.isAlive()) return;
        if (age % DARK_EVERY == 40) darken(level);
        if (age % FOLD_EVERY == 100) fold(level, target);
    }

    private void darken(ServerLevel level) {
        for (BlockPos pos : BlockPos.betweenClosed(self.blockPosition().offset(-12, -1, -12),
                self.blockPosition().offset(12, 6, 12))) {
            if (level.getBlockState(pos).is(LabBlocks.LAMP)) {
                level.setBlock(pos, LabBlocks.BROKEN_LAMP.defaultBlockState(), 2);
                dark.add(pos.immutable());
            }
        }
        relight = DARK_TICKS;
        for (ServerPlayer player : level.players()) {
            if (player.distanceTo(self) < 24) {
                player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, DARK_TICKS, 0, false, false, true));
            }
        }
        self.playSound(SoundEvents.BEACON_DEACTIVATE, 2, 0.6f);
    }

    /** The lamps he put out come back. */
    private void light(ServerLevel level) {
        for (BlockPos pos : dark) {
            if (level.getBlockState(pos).is(LabBlocks.BROKEN_LAMP)) level.setBlock(pos, LabBlocks.LAMP.defaultBlockState(), 2);
        }
        dark.clear();
    }

    /** Far off, he steps through to beside you; close by, he drags you to him. */
    private void fold(ServerLevel level, LivingEntity target) {
        Vec3 from = self.position();
        if (self.distanceTo(target) > 5) {
            var random = self.getRandom();
            for (int attempt = 0; attempt < 12; attempt++) {
                double angle = random.nextDouble() * Math.PI * 2;
                Vec3 to = new Vec3(target.getX() + Math.cos(angle) * 2.5, target.getY(), target.getZ() + Math.sin(angle) * 2.5);
                // Only where there is room for him.
                if (level.noCollision(self, self.getBoundingBox().move(to.subtract(self.position())))) {
                    self.teleportTo(to.x, to.y, to.z);
                    break;
                }
            }
        } else {
            Vec3 pull = self.position().subtract(target.position()).normalize().scale(0.9).add(0, 0.35, 0);
            target.setDeltaMovement(pull);
            ((dev.linkersee.blackhole.mixin.EntityAccess) target).blackhole$markHurt();
        }
        if (target instanceof ServerPlayer player) {
            player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 100, 0, false, false, true));
            Contamination.set(player, Contamination.get(player) + 8);
        }
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, from.x, from.y + 1.2, from.z, 40, 0.3, 0.8, 0.3, 0.05);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, self.getX(), self.getY() + 1.2, self.getZ(), 40, 0.3, 0.8, 0.3, 0.05);
        self.playSound(SoundEvents.ENDERMAN_TELEPORT, 1.5f, 0.5f);
    }
}
