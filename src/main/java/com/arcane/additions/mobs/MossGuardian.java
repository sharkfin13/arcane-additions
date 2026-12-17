package com.arcane.additions.mobs;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The Golem (class MossGuardian; the Golem of the old Shapeshift spell, as an enemy): slow, a heavy two-fisted slam,
 * takes less physical damage and cannot be hurt by magic at all.
 */
public class MossGuardian extends Monster {
    /** The ticks of rest after a slam before the next one can start (the slam itself takes SLAM_END ticks). */
    private static final int PUNCH_INTERVAL = 10;
    /** The slam: both fists are raised for SLAM_HIT ticks, the hit lands then, and the arms come back until SLAM_END. */
    public static final int SLAM_HIT = 14;
    public static final int SLAM_END = 28;
    private static final EntityDataAccessor<Integer> SLAM =
            SynchedEntityData.defineId(MossGuardian.class, EntityDataSerializers.INT);
    /** Physical damage taken (the old Golem form took 72%). */
    private static final float PHYSICAL_TAKEN = 0.72F;

    public MossGuardian(EntityType<? extends MossGuardian> type, Level level) {
        super(type, level);
        this.xpReward = 30;
        this.setMaxUpStep(1.0F);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 100.0)
                .add(Attributes.ATTACK_DAMAGE, 12.0)
                .add(Attributes.MOVEMENT_SPEED, 0.21)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.6)
                .add(Attributes.ARMOR, 6.0)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(SLAM, 0);
    }

    /** 0 when not slamming, else the ticks since the slam began (the model animates by it). */
    public int slamTick() {
        return this.entityData.get(SLAM);
    }

    void startSlam() {
        if (!this.level().isClientSide && slamTick() == 0) {
            this.entityData.set(SLAM, 1);
            this.playSound(SoundEvents.IRON_GOLEM_ATTACK, 0.8F, 0.6F);
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide) return;
        int s = slamTick();
        if (s <= 0) return;
        s++;
        if (s == SLAM_HIT) landSlam();
        if (s > SLAM_END) s = 0;
        this.entityData.set(SLAM, s);
    }

    /** The moment of the hit: damage to the target if it is still in reach, dust at the fists. */
    private void landSlam() {
        LivingEntity t = this.getTarget();
        if (t != null && t.isAlive() && this.distanceToSqr(t) <= 3.8 * 3.8) {
            this.doHurtTarget(t);
        }
        if (this.level() instanceof ServerLevel sl) {
            Vec3 v = this.getViewVector(1.0F);
            sl.sendParticles(ParticleTypes.POOF, this.getX() + v.x * 1.8, this.getY() + 0.1, this.getZ() + v.z * 1.8,
                    14, 0.5, 0.1, 0.5, 0.05);
            sl.playSound(null, this.getX() + v.x * 1.8, this.getY(), this.getZ() + v.z * 1.8,
                    SoundEvents.GENERIC_EXPLODE, this.getSoundSource(), 0.5F, 1.5F);
        }
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new SlamGoal(this));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 10.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (MobDamage.isMagic(source)) {
            // magic does nothing to it: only a few sparks
            if (this.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.CRIT, this.getX(), this.getY() + 1.4, this.getZ(), 6, 0.3, 0.5, 0.3, 0.1);
            }
            return false;
        }
        if (MobDamage.isPhysical(source)) amount *= PHYSICAL_TAKEN;
        return super.hurt(source, amount);
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.IRON_GOLEM_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.IRON_GOLEM_DEATH;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(SoundEvents.IRON_GOLEM_STEP, 1.0F, 0.9F);
    }

    /** Walks up to the target, then starts the slam (the damage is dealt by the entity when the fists land). */
    private static class SlamGoal extends MeleeAttackGoal {
        private final MossGuardian golem;

        SlamGoal(MossGuardian golem) {
            super(golem, 1.0, false);
            this.golem = golem;
        }

        @Override
        protected int getAttackInterval() {
            return this.adjustedTickDelay(PUNCH_INTERVAL);
        }

        @Override
        protected void checkAndPerformAttack(LivingEntity target, double distSqr) {
            if (golem.slamTick() > 0) return;
            if (distSqr <= this.getAttackReachSqr(target) && this.isTimeToAttack()) {
                this.resetAttackCooldown();
                golem.startSlam();
            }
        }

        @Override
        public void tick() {
            if (golem.slamTick() > 0) {
                LivingEntity t = golem.getTarget();
                if (t != null) golem.getLookControl().setLookAt(t, 30.0F, 30.0F);
                golem.getNavigation().stop();
                return;
            }
            super.tick();
        }
    }
}
