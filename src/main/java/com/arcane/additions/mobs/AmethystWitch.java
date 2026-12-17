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
 * The Sorceress (class AmethystWitch; the Witch of the old Shapeshift spell, as an enemy): small, takes more physical
 * damage, and fights with magic bolts from a distance. A bolt is either gathered with both hands (slower) or flung
 * from the right hand raised out to the side (quicker). Up close she pushes the target away with a burst from her palm. See MobAction for the
 * timing; the bolt leaves (and the palm lands) on the HIT tick.
 */
public class AmethystWitch extends Monster {
    private static final EntityDataAccessor<Integer> ACT =
            SynchedEntityData.defineId(AmethystWitch.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ACT_TICK =
            SynchedEntityData.defineId(AmethystWitch.class, EntityDataSerializers.INT);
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
        this.entityData.define(ACT, 0);
        this.entityData.define(ACT_TICK, 0);
    }

    /** The motion being made (MobAction.W_*), 0 for none. */
    public int actType() {
        return this.entityData.get(ACT);
    }

    /** The ticks since the motion began (0 = none). */
    public int actTick() {
        return this.entityData.get(ACT_TICK);
    }

    public boolean isCasting() {
        return actTick() > 0;
    }

    void start(int type) {
        if (this.level().isClientSide || actTick() > 0) return;
        this.entityData.set(ACT, type);
        this.entityData.set(ACT_TICK, 1);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new BoltGoal(this));
        this.goalSelector.addGoal(2, new PalmGoal(this));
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
        int s = actTick();
        if (s <= 0) return;
        int type = actType();
        int hit = MobAction.hit(false, type);
        s++;
        if (type != MobAction.W_PALM && s < hit && s % 2 == 0 && this.level() instanceof ServerLevel sl) {
            // the spell gathers at her hands (at the raised right hand for the one-handed cast)
            Vec3 v = Vec3.directionFromRotation(0.0F, this.getYRot());
            Vec3 right = new Vec3(-v.z, 0, v.x);
            boolean one = type == MobAction.W_CAST_ONE;
            double up = one ? 1.25 : 1.0;
            double fwd = one ? 0.3 : 0.7;
            double side = one ? 0.6 : 0.0;
            double px = this.getX() + v.x * fwd + right.x * side, pz = this.getZ() + v.z * fwd + right.z * side;
            sl.sendParticles(ParticleTypes.ENCHANT, px, this.getY() + up, pz, 3, 0.2, 0.2, 0.2, 0.3);
            sl.sendParticles(ParticleTypes.WITCH, px, this.getY() + up, pz, 1, 0.1, 0.1, 0.1, 0.0);
        }
        if (s == hit) {
            LivingEntity t = this.getTarget();
            if (type == MobAction.W_PALM) {
                palm(t);
            } else if (t != null && t.isAlive() && this.getSensing().hasLineOfSight(t)) {
                castBolt(t);
            }
        }
        if (s > MobAction.end(false, type)) {
            s = 0;
            this.entityData.set(ACT, 0);
        }
        this.entityData.set(ACT_TICK, s);
    }

    /** The palm burst: a small hit that throws the target back, so she can get her distance again. */
    private void palm(LivingEntity t) {
        if (!(this.level() instanceof ServerLevel sl)) return;
        Vec3 v = Vec3.directionFromRotation(0.0F, this.getYRot());
        sl.sendParticles(ParticleTypes.WITCH, this.getX() + v.x * 0.9, this.getY() + 1.0, this.getZ() + v.z * 0.9,
                12, 0.25, 0.25, 0.25, 0.1);
        sl.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.HOSTILE, 0.8F, 1.8F);
        if (t == null || !t.isAlive() || this.distanceToSqr(t) > 3.2 * 3.2) return;
        if (t.hurt(this.damageSources().mobAttack(this), (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE))) {
            t.knockback(1.2, -v.x, -v.z);
            t.setDeltaMovement(t.getDeltaMovement().add(0, 0.25, 0));
            t.hurtMarked = true;
        }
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
            if (witch.actTick() > 0) {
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
                witch.start(witch.getRandom().nextBoolean() ? MobAction.W_CAST_TWO : MobAction.W_CAST_ONE);
                cooldown = 7 + witch.getRandom().nextInt(25);
            }
        }
    }

    /** Close by: walks in and pushes the target away with the palm burst. */
    private static class PalmGoal extends MeleeAttackGoal {
        private final AmethystWitch witch;
        private int rest;

        PalmGoal(AmethystWitch witch) {
            super(witch, 1.0, false);
            this.witch = witch;
        }

        @Override
        protected void checkAndPerformAttack(LivingEntity target, double distSqr) {
            if (witch.actTick() > 0) return;
            if (rest > 0) {
                rest--;
                return;
            }
            if (distSqr <= this.getAttackReachSqr(target)) {
                witch.start(MobAction.W_PALM);
                rest = 14;
            }
        }

        @Override
        public void tick() {
            if (witch.actTick() > 0) {
                LivingEntity t = witch.getTarget();
                if (t != null) witch.getLookControl().setLookAt(t, 30.0F, 30.0F);
                witch.getNavigation().stop();
                return;
            }
            super.tick();
        }
    }
}
