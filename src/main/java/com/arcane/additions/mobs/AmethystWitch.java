package com.arcane.additions.mobs;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/**
 * The Sorceress (class AmethystWitch; the Witch of the old Shapeshift spell, as an enemy): small, a weak punch, takes
 * more physical damage, and fights with magic bolts from a distance that hurt more than a normal mob's ranged attack.
 * A bolt takes a moment to gather (CAST_FIRE ticks, with sparks at her hands) before it leaves.
 */
public class AmethystWitch extends Monster {
    /** 0 when not casting, else the ticks since the cast began: the bolt leaves at CAST_FIRE, the arms are down at CAST_END. */
    private static final EntityDataAccessor<Integer> CAST =
            SynchedEntityData.defineId(AmethystWitch.class, EntityDataSerializers.INT);
    public static final int CAST_FIRE = 12;
    public static final int CAST_END = 26;
    /** Physical damage taken (the old Witch form took 130%). */
    private static final float PHYSICAL_TAKEN = 1.30F;
    /** The damage of one magic bolt. */
    private static final float BOLT_DAMAGE = 8.0F;

    public AmethystWitch(EntityType<? extends AmethystWitch> type, Level level) {
        super(type, level);
        this.xpReward = 20;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 36.0)
                .add(Attributes.ATTACK_DAMAGE, 3.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(CAST, 0);
    }

    /** The ticks since the cast began (0 = not casting); the model animates by it. */
    public int castTick() {
        return this.entityData.get(CAST);
    }

    public boolean isCasting() {
        return castTick() > 0;
    }

    void startCast() {
        if (!this.level().isClientSide && castTick() == 0) this.entityData.set(CAST, 1);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new BoltGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, false));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide) return;
        int s = castTick();
        if (s <= 0) return;
        s++;
        if (s < CAST_FIRE && s % 2 == 0 && this.level() instanceof ServerLevel sl) {
            // the spell gathers in front of her hands
            Vec3 v = this.getViewVector(1.0F);
            sl.sendParticles(ParticleTypes.ENCHANT, this.getX() + v.x * 0.7, this.getY() + 1.0, this.getZ() + v.z * 0.7,
                    3, 0.2, 0.2, 0.2, 0.3);
            sl.sendParticles(ParticleTypes.WITCH, this.getX() + v.x * 0.7, this.getY() + 1.0, this.getZ() + v.z * 0.7,
                    1, 0.1, 0.1, 0.1, 0.0);
        }
        if (s == CAST_FIRE) {
            LivingEntity t = this.getTarget();
            if (t != null && t.isAlive() && this.getSensing().hasLineOfSight(t)) castBolt(t);
        }
        if (s > CAST_END) s = 0;
        this.entityData.set(CAST, s);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!MobDamage.isMagic(source) && MobDamage.isPhysical(source)) amount *= PHYSICAL_TAKEN;
        return super.hurt(source, amount);
    }

    /** One magic bolt: a line of purple sparks to the target, and the damage at once. */
    void castBolt(LivingEntity target) {
        if (!(this.level() instanceof ServerLevel sl)) return;
        Vec3 from = this.getEyePosition();
        Vec3 to = target.getEyePosition();
        Vec3 d = to.subtract(from);
        int steps = Math.max(2, (int) (d.length() * 3));
        for (int i = 0; i <= steps; i++) {
            Vec3 p = from.add(d.scale(i / (double) steps));
            sl.sendParticles(ParticleTypes.WITCH, p.x, p.y, p.z, 1, 0.03, 0.03, 0.03, 0.0);
            if (i % 3 == 0) sl.sendParticles(ParticleTypes.ENCHANT, p.x, p.y, p.z, 1, 0.1, 0.1, 0.1, 0.0);
        }
        sl.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.HOSTILE, 1.0F, 1.2F);
        target.hurt(this.damageSources().indirectMagic(this, this), BOLT_DAMAGE);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.WITCH_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.WITCH_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.WITCH_DEATH;
    }

    /** Keeps its distance and casts a bolt every two or three seconds while it can see the target. */
    private static class BoltGoal extends Goal {
        private final AmethystWitch witch;
        private int cooldown = 30;

        BoltGoal(AmethystWitch witch) {
            this.witch = witch;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity t = witch.getTarget();
            if (t == null || !t.isAlive()) return false;
            double d = witch.distanceToSqr(t);
            // closer than 3 blocks the punch is used instead
            return d >= 9.0 && d <= 20.0 * 20.0 && witch.getSensing().hasLineOfSight(t);
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void tick() {
            LivingEntity t = witch.getTarget();
            if (t == null) return;
            witch.getLookControl().setLookAt(t, 30.0F, 30.0F);
            if (witch.castTick() > 0) {
                witch.getNavigation().stop();
                return;
            }
            double d = witch.distanceToSqr(t);
            if (d > 12.0 * 12.0) {
                witch.getNavigation().moveTo(t, 1.0);
            } else {
                witch.getNavigation().stop();
            }
            if (--cooldown <= 0) {
                witch.startCast();
                cooldown = 7 + witch.getRandom().nextInt(25);
            }
        }
    }
}
