package dev.linkersee.blackhole.lab;

import dev.linkersee.lib.Flames;
import java.util.EnumSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;

/**
 * Staff who never left. The plain one walks up and strikes with both fists; the burner keeps a few steps away
 * and sprays fire, raising its weapon first so there is time to move.
 */
public final class Sanitar extends Monster {
    Sanitar(EntityType<? extends Sanitar> type, Level level) {
        super(type, level);
    }

    public boolean burner() {
        return getType() == LabMobs.BURNER;
    }

    static AttributeSupplier.Builder attributes(double health, double speed) {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, health)
                .add(Attributes.MOVEMENT_SPEED, speed)
                .add(Attributes.ATTACK_DAMAGE, 2)
                .add(Attributes.FOLLOW_RANGE, 20);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, burner() ? new SprayGoal() : new MeleeAttackGoal(this, 1.0, false));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.7));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
            EntitySpawnReason reason, SpawnGroupData data) {
        SpawnGroupData result = super.finalizeSpawn(level, difficulty, reason, data);
        if (burner()) {
            setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(LabMobs.INCINERATOR));
            setDropChance(EquipmentSlot.MAINHAND, 0.3f);
        }
        return result;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        // Breathing through a filter.
        return SoundEvents.PLAYER_BREATH;
    }

    /** Approach, raise the weapon, spray, let it cool. */
    private final class SprayGoal extends Goal {
        private static final int WARM_UP = 18;
        private static final int BURST = 30;
        private static final int COOL = 30;
        private static final double RANGE = 6;

        private int time;

        private SprayGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = getTarget();
            return target != null && target.isAlive();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            time = 0;
        }

        @Override
        public void stop() {
            setAggressive(false);
            getNavigation().stop();
        }

        @Override
        public void tick() {
            LivingEntity target = getTarget();
            if (target == null) return;
            getLookControl().setLookAt(target, 30, 30);
            boolean reach = distanceTo(target) < RANGE && hasLineOfSight(target);
            if (time == 0 && !reach) {
                setAggressive(false);
                getNavigation().moveTo(target, 1.0);
                return;
            }
            getNavigation().stop();
            setAggressive(true);
            time++;
            // The aim follows slowly once the fire is on, so it can be side-stepped.
            var to = target.getEyePosition().subtract(getEyePosition());
            float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
            float pitch = (float) -Math.toDegrees(Math.atan2(to.y, Math.sqrt(to.x * to.x + to.z * to.z)));
            float turn = time < WARM_UP ? 20 : 3;
            setYRot(net.minecraft.util.Mth.approachDegrees(getYRot(), yaw, turn));
            setXRot(net.minecraft.util.Mth.approachDegrees(getXRot(), pitch, turn));
            yBodyRot = getYRot();
            yHeadRot = getYRot();
            if (time == WARM_UP) playSound(SoundEvents.FIRECHARGE_USE, 1, 0.7f);
            if (time > WARM_UP && time <= WARM_UP + BURST) {
                Flames.spray((ServerLevel) level(), Sanitar.this, RANGE, 1.5f);
                if (time % 8 == 0) playSound(SoundEvents.BLAZE_SHOOT, 0.5f, 0.6f);
            }
            if (time >= WARM_UP + BURST) setAggressive(false);
            if (time >= WARM_UP + BURST + COOL) time = 0;
        }
    }
}
