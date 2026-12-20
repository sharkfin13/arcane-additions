package com.arcane.additions.mobs;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The Golem (class MossGuardian; the Golem of the old Shapeshift spell, as an enemy): slow, heavy blows, takes less
 * physical damage and cannot be hurt by magic at all. It has four attacks (see MobAction for their timing): a
 * two-fisted overhead slam, a right and a left hook (often one right after the other) and an uppercut. The damage
 * lands on the HIT tick of the motion, so stepping away during the wind-up dodges it. From a few blocks away it
 * crouches and leaps at the target, landing fists first with a shockwave around it (it takes no fall damage).
 */
public class MossGuardian extends Monster {
    /** The ticks of rest after an attack before the next one (a hook is followed by the next blow sooner). */
    private static final int REST = 4;
    private static final int COMBO_REST = 0;
    private static final EntityDataAccessor<Integer> ACT =
            SynchedEntityData.defineId(MossGuardian.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ACT_TICK =
            SynchedEntityData.defineId(MossGuardian.class, EntityDataSerializers.INT);
    /** Physical damage taken (the old Golem form took 72%). */
    private static final float PHYSICAL_TAKEN = 0.5F;

    private int lastAct;
    private int jumpCooldown = 60;
    private int airWait;

    public MossGuardian(EntityType<? extends MossGuardian> type, Level level) {
        super(type, level);
        this.xpReward = 30;
        this.setMaxUpStep(1.0F);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 250.0)
                .add(Attributes.ATTACK_DAMAGE, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.21)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.9)
                .add(Attributes.ARMOR, 18.0)
                .add(Attributes.ARMOR_TOUGHNESS, 8.0)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(ACT, 0);
        this.entityData.define(ACT_TICK, 0);
    }

    /** The attack being made (MobAction.G_*), 0 for none. */
    public int actType() {
        return this.entityData.get(ACT);
    }

    /** The ticks since the attack began (0 = no attack). */
    public int actTick() {
        return this.entityData.get(ACT_TICK);
    }

    boolean busy() {
        return actTick() > 0;
    }

    /** Picks the next attack: a hook is often answered by the other hook. */
    int startAttack() {
        int type;
        float r = this.getRandom().nextFloat();
        if (lastAct == MobAction.G_HOOK_R && r < 0.6F) {
            type = MobAction.G_HOOK_L;
        } else if (lastAct == MobAction.G_HOOK_L && r < 0.35F) {
            type = MobAction.G_UPPER;
        } else {
            r = this.getRandom().nextFloat();
            type = r < 0.35F ? MobAction.G_SLAM : r < 0.65F ? MobAction.G_HOOK_R : r < 0.82F ? MobAction.G_HOOK_L : MobAction.G_UPPER;
        }
        lastAct = type;
        this.entityData.set(ACT, type);
        this.entityData.set(ACT_TICK, 1);
        this.playSound(SoundEvents.IRON_GOLEM_ATTACK, 0.6F, type == MobAction.G_SLAM ? 0.55F : 0.8F);
        return (type == MobAction.G_HOOK_R || type == MobAction.G_HOOK_L) ? COMBO_REST : REST;
    }

    boolean canJump() {
        return jumpCooldown <= 0 && !busy() && this.onGround();
    }

    void startJump() {
        lastAct = MobAction.G_JUMP;
        airWait = 0;
        this.entityData.set(ACT, MobAction.G_JUMP);
        this.entityData.set(ACT_TICK, 1);
        this.playSound(SoundEvents.IRON_GOLEM_ATTACK, 0.8F, 0.5F);
    }

    /** The leap: aimed so that it comes down next to the target. */
    private void launch() {
        LivingEntity t = this.getTarget();
        Vec3 to = t != null ? t.position().subtract(this.position()) : Vec3.directionFromRotation(0, this.getYRot()).scale(6);
        Vec3 flat = new Vec3(to.x, 0, to.z);
        double d = Math.max(0.0, flat.length() - 1.6);
        // in the air a mob keeps 91% of its speed each tick, so over the ~18 ticks of flight it covers about 9.5x
        double v = Math.min(1.3, d / 9.5);
        Vec3 h = flat.lengthSqr() < 1.0E-4 ? Vec3.ZERO : flat.normalize().scale(v);
        this.setDeltaMovement(h.x, 0.78, h.z);
        this.hasImpulse = true;
        this.playSound(SoundEvents.RAVAGER_ROAR, 0.6F, 1.6F);
        if (this.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.POOF, this.getX(), this.getY() + 0.1, this.getZ(), 10, 0.5, 0.05, 0.5, 0.04);
        }
    }

    /** Lands fists first: everything around it is hit and thrown up and away. */
    private void landJump() {
        if (!(this.level() instanceof ServerLevel sl)) return;
        double r = 3.6;
        float dmg = (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE) * 1.2F;
        for (LivingEntity v : this.level().getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(r, 1.5, r),
                x -> x != this && x.isAlive() && !(x instanceof MossGuardian))) {
            double dx = v.getX() - this.getX(), dz = v.getZ() - this.getZ();
            double dist = Math.sqrt(dx * dx + dz * dz);
            if (dist > r + v.getBbWidth() * 0.5) continue;
            if (v.hurt(this.damageSources().mobAttack(this), dmg)) {
                if (dist > 1.0E-3) v.knockback(0.9, -dx / dist, -dz / dist);
                v.setDeltaMovement(v.getDeltaMovement().add(0, 0.5, 0));
                v.hurtMarked = true;
            }
        }
        BlockState ground = this.level().getBlockState(this.blockPosition().below());
        if (ground.isAir()) ground = Blocks.DIRT.defaultBlockState();
        sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), this.getX(), this.getY() + 0.1, this.getZ(),
                50, 1.6, 0.1, 1.6, 0.15);
        sl.sendParticles(ParticleTypes.POOF, this.getX(), this.getY() + 0.2, this.getZ(), 20, 1.8, 0.1, 1.8, 0.05);
        sl.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.GENERIC_EXPLODE, this.getSoundSource(), 0.9F, 0.8F);
        sl.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ANVIL_LAND, this.getSoundSource(), 0.6F, 0.5F);
        jumpCooldown = 90 + this.getRandom().nextInt(40);
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false; // it lands on purpose
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide) return;
        if (jumpCooldown > 0) jumpCooldown--;
        int s = actTick();
        if (s <= 0) return;
        int type = actType();
        s++;
        if (type == MobAction.G_JUMP) {
            int land = MobAction.hit(true, type);
            if (s == MobAction.G_JUMP_LAUNCH) launch();
            if (s > MobAction.G_JUMP_LAUNCH && s < land) {
                if (s >= MobAction.G_JUMP_LAUNCH + 4 && this.onGround()) {
                    s = land;
                } else if (s == land - 1 && !this.onGround() && airWait++ < 60) {
                    s = land - 2; // still falling: hold the falling pose
                }
            }
            if (s == land) landJump();
            if (s > MobAction.end(true, type)) {
                s = 0;
                this.entityData.set(ACT, 0);
            }
            this.entityData.set(ACT_TICK, s);
            return;
        }
        if (s == MobAction.hit(true, type) - MobAction.SNAP) {
            // the swing itself: a whoosh as the fist starts to move
            this.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.7F, 0.5F);
        }
        if (s == MobAction.hit(true, type)) landBlow(type);
        if (s > MobAction.end(true, type)) {
            s = 0;
            this.entityData.set(ACT, 0);
        }
        this.entityData.set(ACT_TICK, s);
    }

    /** The moment of the hit: the target takes the blow if it is still in reach and in front. */
    private void landBlow(int type) {
        if (!(this.level() instanceof ServerLevel sl)) return;
        Vec3 look = Vec3.directionFromRotation(0.0F, this.getYRot());
        double reach = type == MobAction.G_SLAM ? 3.8 : 3.3;
        Vec3 fist = this.position().add(look.scale(1.6));
        LivingEntity t = this.getTarget();
        boolean hit = false;
        if (t != null && t.isAlive() && this.distanceToSqr(t) <= reach * reach) {
            Vec3 to = t.position().subtract(this.position()).multiply(1, 0, 1).normalize();
            if (to.dot(look) > 0.2) {
                float base = (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE);
                float mult = switch (type) {
                    case MobAction.G_SLAM -> 1.3F;
                    case MobAction.G_UPPER -> 1.0F;
                    default -> 0.8F;
                };
                hit = t.hurt(this.damageSources().mobAttack(this), base * mult);
                if (hit) {
                    Vec3 side = new Vec3(-look.z, 0, look.x); // to the golem's right
                    switch (type) {
                        case MobAction.G_SLAM -> t.setDeltaMovement(t.getDeltaMovement().add(0, 0.45, 0));
                        case MobAction.G_UPPER -> {
                            t.knockback(0.5, -look.x, -look.z);
                            t.setDeltaMovement(t.getDeltaMovement().add(0, 0.6, 0));
                        }
                        // a right hook sends the target to the golem's left, a left hook to its right
                        // (knockback pushes AWAY from the given direction)
                        case MobAction.G_HOOK_R -> t.knockback(0.9, side.x, side.z);
                        default -> t.knockback(0.9, -side.x, -side.z);
                    }
                    t.hurtMarked = true;
                    sl.sendParticles(ParticleTypes.CRIT, t.getX(), t.getY() + t.getBbHeight() * 0.6, t.getZ(),
                            12, 0.3, 0.3, 0.3, 0.4);
                    sl.playSound(null, t.getX(), t.getY(), t.getZ(), SoundEvents.PLAYER_ATTACK_STRONG,
                            this.getSoundSource(), 1.0F, 0.6F);
                }
            }
        }
        if (type == MobAction.G_SLAM) {
            sl.sendParticles(ParticleTypes.POOF, fist.x, this.getY() + 0.1, fist.z, 16, 0.6, 0.1, 0.6, 0.06);
            sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, fist.x, this.getY() + 0.1, fist.z, 4, 0.4, 0.05, 0.4, 0.01);
            sl.playSound(null, fist.x, this.getY(), fist.z, SoundEvents.GENERIC_EXPLODE, this.getSoundSource(), 0.5F, 1.4F);
        } else if (!hit) {
            sl.sendParticles(ParticleTypes.SWEEP_ATTACK, fist.x, this.getY() + 1.6, fist.z, 1, 0, 0, 0, 0);
        }
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new BlowGoal(this));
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

    /** Walks up to the target, then starts an attack (the damage is dealt by the entity when the blow lands). */
    private static class BlowGoal extends MeleeAttackGoal {
        private final MossGuardian golem;
        private int rest;

        BlowGoal(MossGuardian golem) {
            super(golem, 1.0, false);
            this.golem = golem;
        }

        @Override
        protected void checkAndPerformAttack(LivingEntity target, double distSqr) {
            if (golem.busy()) return;
            if (distSqr > 5.0 * 5.0 && distSqr < 12.0 * 12.0 && golem.canJump()
                    && golem.getSensing().hasLineOfSight(target) && golem.getRandom().nextInt(8) == 0) {
                golem.startJump();
                return;
            }
            if (rest > 0) {
                rest--;
                return;
            }
            if (distSqr <= this.getAttackReachSqr(target)) {
                rest = golem.startAttack();
            }
        }

        @Override
        public void tick() {
            if (golem.busy()) {
                LivingEntity t = golem.getTarget();
                if (t != null) golem.getLookControl().setLookAt(t, 30.0F, 30.0F);
                golem.getNavigation().stop();
                return;
            }
            super.tick();
        }
    }

    @Override
    public net.minecraft.world.entity.SpawnGroupData finalizeSpawn(net.minecraft.world.level.ServerLevelAccessor level,
            net.minecraft.world.DifficultyInstance difficulty, net.minecraft.world.entity.MobSpawnType reason,
            @org.jetbrains.annotations.Nullable net.minecraft.world.entity.SpawnGroupData data,
            @org.jetbrains.annotations.Nullable net.minecraft.nbt.CompoundTag tag) {
        net.minecraft.world.entity.SpawnGroupData out = super.finalizeSpawn(level, difficulty, reason, data, tag);
        AddonEntities.maybePack(this, level, reason);
        return out;
    }
}
