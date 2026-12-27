package dev.linkersee.blackhole.lab;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** What answers from the other side of a hole. It moves only while nobody is looking at it. */
public final class Echo extends Monster {
    private static final EntityDataAccessor<Boolean> WATCHED =
            SynchedEntityData.defineId(Echo.class, EntityDataSerializers.BOOLEAN);
    private static final double SIGHT = 32;

    Echo(EntityType<? extends Echo> type, Level level) {
        super(type, level);
    }

    static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 16)
                .add(Attributes.MOVEMENT_SPEED, 0.36)
                .add(Attributes.ATTACK_DAMAGE, 4)
                .add(Attributes.FOLLOW_RANGE, 32);
    }

    /** True while somebody's eyes hold it still. */
    public boolean watched() {
        return entityData.get(WATCHED);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(WATCHED, false);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    private boolean seen(ServerLevel level) {
        Vec3 middle = position().add(0, getBbHeight() * 0.6, 0);
        for (var player : level.players()) {
            if (player.isSpectator() || !player.isAlive()) continue;
            Vec3 to = middle.subtract(player.getEyePosition());
            double distance = to.length();
            if (distance > SIGHT || player.getLookAngle().dot(to.scale(1 / distance)) < 0.55) continue;
            if (player.hasLineOfSight(this)) return true;
        }
        return false;
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        boolean seen = seen(level);
        if (seen != watched()) {
            entityData.set(WATCHED, seen);
            if (!seen) level.playSound(null, blockPosition(), SoundEvents.SCULK_CLICKING, getSoundSource(), 1, 0.5f);
        }
        if (seen) {
            getNavigation().stop();
        } else if (getTarget() != null && getNavigation().isDone() && !isWithinMeleeAttackRange(getTarget())) {
            // The attack goal rarely paths again to someone who only turned away, so it sets off by itself.
            getNavigation().moveTo(getTarget(), 1.0);
        }
    }

    @Override
    public void travel(Vec3 input) {
        super.travel(watched() ? Vec3.ZERO : input);
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        return !watched() && super.doHurtTarget(level, target);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel server && source.getEntity() instanceof Player) {
            server.addFreshEntity(new ItemEntity(server, getX(), getY() + 0.5, getZ(), new ItemStack(LabGear.SHARD)));
        }
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ENDERMITE_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ENDERMITE_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 0.5f;
    }
}
