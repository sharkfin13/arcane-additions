package com.arcane.additions.mobs;

import com.arcane.additions.compat.EpicFightHooks;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;
import virtuoel.pehkui.api.ScaleData;
import virtuoel.pehkui.api.ScaleTypes;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * The Labyrinth Minotaur: a boss. All of its movement (walking, breathing, the overhead axe slam, the sweep, the
 * charge, the roar and the stagger after hitting a wall) is computed in code from the state that this class keeps
 * and syncs. With Epic Fight installed, keyframe animations are played instead (see compat.epicfight).
 * Attacks: Axe Slam (close range, shockwave), Sweep (a wide horizontal axe sweep; enraged the swing carries it round in a full spin),
 * Charge (long range, stuns itself when it hits a wall) and, below half health, a Roar that enrages it (faster and
 * harder, shorter cooldowns) and makes it swell to 1.15 times its size.
 */
public class LabyrinthMinotaur extends Monster implements GeoEntity {
    public static final int IDLE = 0, SLAM = 1, CHARGE_WINDUP = 2, CHARGE = 3, ROAR = 4, STUN = 5, SWEEP = 6;
    public static final int SLAM_LENGTH = 40, SLAM_HIT = 25, WINDUP_LENGTH = 24, CHARGE_LENGTH = 44,
            ROAR_LENGTH = 50, ROAR_PULSE = 15, STUN_LENGTH = 70, SWEEP_LENGTH = 48;

    private static final EntityDataAccessor<Integer> STATE =
            SynchedEntityData.defineId(LabyrinthMinotaur.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> STATE_TICKS =
            SynchedEntityData.defineId(LabyrinthMinotaur.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> ENRAGED =
            SynchedEntityData.defineId(LabyrinthMinotaur.class, EntityDataSerializers.BOOLEAN);

    private static final UUID ENRAGE_SPEED = UUID.fromString("5d2a6f0e-3b1c-4f4e-9a57-1c7f0d0b7a01");
    private static final UUID ENRAGE_DAMAGE = UUID.fromString("5d2a6f0e-3b1c-4f4e-9a57-1c7f0d0b7a02");
    private static final RawAnimation BLANK = RawAnimation.begin().thenLoop("blank");

    private final ServerBossEvent bossEvent = new ServerBossEvent(
            Component.translatable("entity.arcane_additions.labyrinth_minotaur"),
            BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    /** Enraged, the boss swells to this size (Pehkui), over ENRAGE_GROW ticks. */
    private static final float ENRAGED_SCALE = 1.15F;
    private static final int ENRAGE_GROW = 30;

    // server side
    public int slamCooldown = 60;
    public int chargeCooldown = 120;
    public int sweepCooldown = 80;
    private Vec3 chargeDir = Vec3.ZERO;
    private final Set<Integer> chargeHits = new HashSet<>();
    private final Set<Integer> sweepHits = new HashSet<>();

    // client side blends, so the poses ease in and out
    private float chargeBlend, chargeBlendO, stunBlend, stunBlendO, roarBlend, roarBlendO;

    public LabyrinthMinotaur(EntityType<? extends LabyrinthMinotaur> type, Level level) {
        super(type, level);
        this.xpReward = 150;
        this.setMaxUpStep(1.1F);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 3200.0)
                .add(Attributes.ATTACK_DAMAGE, 140.0)
                .add(Attributes.MOVEMENT_SPEED, 0.27)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.ARMOR, 8.0)
                .add(Attributes.FOLLOW_RANGE, 40.0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new MinotaurAttackGoal(this));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.6));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(STATE, IDLE);
        this.entityData.define(STATE_TICKS, 0);
        this.entityData.define(ENRAGED, false);
    }

    // ---------------------------------------------------------------- state

    public int getState() {
        return this.entityData.get(STATE);
    }

    public int getStateTicks() {
        return this.entityData.get(STATE_TICKS);
    }

    public boolean isEnraged() {
        return this.entityData.get(ENRAGED);
    }

    public void startState(int state) {
        this.entityData.set(STATE, state);
        this.entityData.set(STATE_TICKS, 0);
        this.getNavigation().stop();
        if (state == CHARGE) {
            this.chargeHits.clear();
        }
        if (state == SWEEP) {
            this.sweepHits.clear();
        }
        EpicFightHooks.minotaurState(this, state);
    }

    private void endState(int slamCd, int chargeCd) {
        if (slamCd > this.slamCooldown) this.slamCooldown = slamCd;
        if (chargeCd > this.chargeCooldown) this.chargeCooldown = chargeCd;
        this.startState(IDLE);
    }

    private void setEnraged() {
        if (isEnraged()) return;
        this.entityData.set(ENRAGED, true);
        applyEnrage();
    }

    private void applyEnrage() {
        var speed = this.getAttribute(Attributes.MOVEMENT_SPEED);
        var damage = this.getAttribute(Attributes.ATTACK_DAMAGE);
        if (speed != null) {
            speed.removeModifier(ENRAGE_SPEED);
            speed.addPermanentModifier(new AttributeModifier(ENRAGE_SPEED, "minotaur enrage", 0.25, AttributeModifier.Operation.MULTIPLY_BASE));
        }
        if (damage != null) {
            damage.removeModifier(ENRAGE_DAMAGE);
            damage.addPermanentModifier(new AttributeModifier(ENRAGE_DAMAGE, "minotaur enrage", 0.25, AttributeModifier.Operation.MULTIPLY_BASE));
        }
        this.bossEvent.setColor(BossEvent.BossBarColor.PURPLE);
    }

    // ---------------------------------------------------------------- server tick

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        this.bossEvent.setProgress(this.getHealth() / this.getMaxHealth());
        if (this.slamCooldown > 0) this.slamCooldown--;
        if (this.chargeCooldown > 0) this.chargeCooldown--;
        if (this.sweepCooldown > 0) this.sweepCooldown--;
        if (isEnraged()) {
            // swollen with rage (kept up every tick, so it also holds after a reload)
            ScaleData size = ScaleTypes.BASE.getScaleData(this);
            if (Math.abs(size.getTargetScale() - ENRAGED_SCALE) > 0.001F) {
                size.setScaleTickDelay(ENRAGE_GROW);
                size.setTargetScale(ENRAGED_SCALE);
            }
        }
        tickState();
    }

    private void turnToward(Vec3 pos, float maxStep) {
        double dx = pos.x - this.getX();
        double dz = pos.z - this.getZ();
        float want = (float) (Mth.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0F;
        float y = Mth.approachDegrees(this.getYRot(), want, maxStep);
        this.setYRot(y);
        this.yBodyRot = y;
        this.yHeadRot = y;
    }

    private void tickState() {
        int s = getState();
        if (s == IDLE) return;
        int t = getStateTicks() + 1;
        this.entityData.set(STATE_TICKS, t);
        LivingEntity target = this.getTarget();
        boolean enraged = isEnraged();

        switch (s) {
            case SLAM -> {
                this.getNavigation().stop();
                if (target != null && t < 18) turnToward(target.position(), 25.0F);
                if (t == SLAM_HIT) doSlam();
                if (t >= SLAM_LENGTH) {
                    if (this.sweepCooldown < 20) this.sweepCooldown = 20;
                    endState(enraged ? 20 : 45, 0);
                }
            }
            case SWEEP -> {
                this.getNavigation().stop();
                if (target != null && t < 14) turnToward(target.position(), 30.0F);
                if (t == 1) this.playSound(SoundEvents.RAVAGER_ROAR, 1.5F, 1.3F);
                if (t >= 17 && t <= 24) sweepHit(t, 17, 24, 85.0F, -85.0F, false);
                if (enraged) {
                    // the swing does not stop: it carries the boss round in a full spin
                    if (t == 26) this.sweepHits.clear();
                    if (t >= 26 && t <= 38) sweepHit(t, 26, 38, -85.0F, -445.0F, true);
                }
                if (t >= SWEEP_LENGTH) {
                    this.sweepCooldown = enraged ? 35 : 60;
                    endState(25, 0);
                }
            }
            case CHARGE_WINDUP -> {
                this.getNavigation().stop();
                if (target != null) turnToward(target.position(), 40.0F);
                if (t == 1) this.playSound(SoundEvents.RAVAGER_ROAR, 2.0F, 1.1F);
                if (this.level() instanceof ServerLevel sl && t % 3 == 0) {
                    BlockState below = groundState();
                    Vec3 fwd = Vec3.directionFromRotation(0, this.getYRot());
                    sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, below),
                            this.getX() + fwd.x, this.getY() + 0.1, this.getZ() + fwd.z, 6, 0.5, 0.05, 0.5, 0.05);
                }
                if (t >= WINDUP_LENGTH) {
                    Vec3 dir = target != null
                            ? new Vec3(target.getX() - this.getX(), 0, target.getZ() - this.getZ())
                            : Vec3.directionFromRotation(0, this.getYRot());
                    this.chargeDir = dir.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0, this.getYRot()) : dir.normalize();
                    this.startState(CHARGE);
                }
            }
            case CHARGE -> tickCharge(t, enraged);
            case ROAR -> {
                this.getNavigation().stop();
                if (target != null) turnToward(target.position(), 20.0F);
                if (t == 1) this.playSound(SoundEvents.RAVAGER_ROAR, 3.0F, 0.7F);
                if (t == ROAR_PULSE) doRoar();
                if (t >= ROAR_LENGTH) endState(0, 0);
            }
            case STUN -> {
                this.getNavigation().stop();
                if (this.level() instanceof ServerLevel sl && t % 8 == 0) {
                    sl.sendParticles(ParticleTypes.CRIT, this.getX(), this.getY() + 3.0, this.getZ(), 6, 0.4, 0.2, 0.4, 0.1);
                }
                if (t >= STUN_LENGTH) endState(0, 0);
            }
            default -> startState(IDLE);
        }
    }

    private BlockState groundState() {
        BlockState state = this.level().getBlockState(this.blockPosition().below());
        return state.isAir() ? Blocks.DIRT.defaultBlockState() : state;
    }

    private void doSlam() {
        boolean enraged = isEnraged();
        Vec3 fwd = Vec3.directionFromRotation(0, this.getYRot());
        Vec3 center = this.position().add(fwd.scale(3.4));
        float radius = enraged ? 4.6F : 3.8F;
        float damage = (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE) * 1.2F;
        AABB box = new AABB(center, center).inflate(radius, 2.0, radius);
        for (LivingEntity v : this.level().getEntitiesOfClass(LivingEntity.class, box,
                e -> e != this && e.isAlive() && !(e instanceof LabyrinthMinotaur))) {
            if (v.position().distanceTo(center) > radius + v.getBbWidth() * 0.5F) continue;
            v.hurt(this.damageSources().mobAttack(this), damage);
            Vec3 push = new Vec3(v.getX() - this.getX(), 0, v.getZ() - this.getZ());
            push = push.lengthSqr() < 1.0E-4 ? fwd : push.normalize();
            v.push(push.x * 1.1, 0.55, push.z * 1.1);
            v.hurtMarked = true;
        }
        this.playSound(SoundEvents.IRON_GOLEM_ATTACK, 2.0F, 0.6F);
        this.level().playSound(null, center.x, center.y, center.z, SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 1.2F, 0.7F);
        if (this.level() instanceof ServerLevel sl) {
            BlockState below = groundState();
            sl.sendParticles(ParticleTypes.EXPLOSION, center.x, center.y + 0.3, center.z, 3, radius * 0.3, 0.1, radius * 0.3, 0.0);
            sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, below), center.x, center.y + 0.2, center.z,
                    60, radius * 0.5, 0.2, radius * 0.5, 0.15);
            sl.sendParticles(ParticleTypes.POOF, center.x, center.y + 0.2, center.z, 25, radius * 0.5, 0.1, radius * 0.5, 0.05);
        }
    }

    /**
     * One tick of a sweep: the axe is at bearing phi (degrees, positive to the boss's right; it goes from phiFrom to
     * phiTo over start..end) and everything near that bearing is hit once. The first sweep goes from the right to
     * the left and throws to the left; the enraged spin goes on round a full turn and throws everything outwards.
     */
    private void sweepHit(int t, int start, int end, float phiFrom, float phiTo, boolean spin) {
        boolean enraged = isEnraged();
        float q = (float) (t - start) / (float) (end - start);
        float e = q * q * (3.0F - 2.0F * q);
        float phi = Mth.lerp(e, phiFrom, phiTo);
        float yaw = this.getYRot();
        double radius = enraged ? 6.4 : 5.6;
        float damage = (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE) * 1.1F;
        Vec3 fwd = Vec3.directionFromRotation(0, yaw);
        Vec3 left = new Vec3(Mth.cos(yaw * Mth.DEG_TO_RAD), 0, Mth.sin(yaw * Mth.DEG_TO_RAD));
        // the axe moves faster in the spin, so each tick covers a wider slice
        float width = spin ? 38.0F : 28.0F;
        AABB box = this.getBoundingBox().inflate(radius, 1.5, radius);
        for (LivingEntity v : this.level().getEntitiesOfClass(LivingEntity.class, box,
                x -> x != this && x.isAlive() && !(x instanceof LabyrinthMinotaur))) {
            double dx = v.getX() - this.getX();
            double dz = v.getZ() - this.getZ();
            double dist = Math.sqrt(dx * dx + dz * dz);
            if (dist > radius + v.getBbWidth() * 0.5) continue;
            float bearing = Mth.wrapDegrees((float) (Mth.atan2(-dx, dz) * (180.0 / Math.PI)) - yaw);
            if (Math.abs(Mth.wrapDegrees(bearing - phi)) > width) continue;
            if (!this.sweepHits.add(v.getId())) continue;
            v.hurt(this.damageSources().mobAttack(this), damage);
            if (spin && dist > 1.0E-3) {
                v.push(dx / dist * 1.3, 0.45, dz / dist * 1.3);
            } else {
                v.push(left.x * 1.2 + fwd.x * 0.45, 0.4, left.z * 1.2 + fwd.z * 0.45);
            }
            v.hurtMarked = true;
            this.level().playSound(null, v.getX(), v.getY(), v.getZ(), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.HOSTILE, 1.2F, 0.7F);
        }
        if (t == start) {
            this.level().playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 2.0F, spin ? 0.5F : 0.6F);
        }
    }

    private void tickCharge(int t, boolean enraged) {
        double speed = enraged ? 0.82 : 0.68;
        Vec3 d = this.chargeDir;
        this.setDeltaMovement(d.x * speed, this.getDeltaMovement().y, d.z * speed);
        this.hasImpulse = true;
        float yaw = (float) (Mth.atan2(d.z, d.x) * (180.0 / Math.PI)) - 90.0F;
        this.setYRot(yaw);
        this.yBodyRot = yaw;
        this.yHeadRot = yaw;

        float damage = (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE) * 1.4F;
        AABB hit = this.getBoundingBox().inflate(0.35, 0.1, 0.35).move(d.scale(0.6));
        for (LivingEntity v : this.level().getEntitiesOfClass(LivingEntity.class, hit,
                e -> e != this && e.isAlive() && !(e instanceof LabyrinthMinotaur))) {
            if (!this.chargeHits.add(v.getId())) continue;
            v.hurt(this.damageSources().mobAttack(this), damage);
            v.push(d.x * 1.7, 0.6, d.z * 1.7);
            v.hurtMarked = true;
            this.playSound(SoundEvents.RAVAGER_ATTACK, 1.5F, 0.8F);
        }
        if (this.level() instanceof ServerLevel sl && t % 2 == 0) {
            sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, groundState()),
                    this.getX(), this.getY() + 0.1, this.getZ(), 5, 0.6, 0.05, 0.6, 0.08);
        }
        if (t > 6 && this.horizontalCollision) {
            // slammed into a wall: dazed
            this.playSound(SoundEvents.ANVIL_LAND, 2.0F, 0.5F);
            this.playSound(SoundEvents.RAVAGER_STUNNED, 2.0F, 0.8F);
            if (this.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.EXPLOSION, this.getX() + d.x * 1.2, this.getY() + 1.5, this.getZ() + d.z * 1.2, 2, 0.5, 0.5, 0.5, 0.0);
            }
            this.setDeltaMovement(Vec3.ZERO);
            this.startState(STUN);
            this.chargeCooldown = enraged ? 110 : 160;
            return;
        }
        if (t >= CHARGE_LENGTH) {
            this.setDeltaMovement(Vec3.ZERO);
            endState(15, enraged ? 100 : 150);
        }
    }

    private void doRoar() {
        setEnraged();
        if (this.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.SONIC_BOOM, this.getX(), this.getY() + 3.0, this.getZ(), 1, 0, 0, 0, 0);
            sl.sendParticles(ParticleTypes.POOF, this.getX(), this.getY() + 0.5, this.getZ(), 40, 2.0, 0.3, 2.0, 0.1);
        }
        AABB box = this.getBoundingBox().inflate(12.0, 4.0, 12.0);
        for (Player p : this.level().getEntitiesOfClass(Player.class, box, e -> e.isAlive() && !e.isSpectator())) {
            p.hurt(this.damageSources().mobAttack(this), 60.0F);
            Vec3 push = new Vec3(p.getX() - this.getX(), 0, p.getZ() - this.getZ());
            push = push.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : push.normalize();
            p.push(push.x * 1.4, 0.4, push.z * 1.4);
            p.hurtMarked = true;
        }
    }

    // ---------------------------------------------------------------- client tick

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            int s = getState();
            this.chargeBlendO = this.chargeBlend;
            this.stunBlendO = this.stunBlend;
            this.roarBlendO = this.roarBlend;
            this.chargeBlend += (((s == CHARGE || s == CHARGE_WINDUP) ? 1.0F : 0.0F) - this.chargeBlend) * 0.25F;
            this.stunBlend += ((s == STUN ? 1.0F : 0.0F) - this.stunBlend) * 0.2F;
            this.roarBlend += ((s == ROAR ? 1.0F : 0.0F) - this.roarBlend) * 0.25F;
        }
    }

    public float chargeBlend(float pt) {
        return Mth.lerp(pt, this.chargeBlendO, this.chargeBlend);
    }

    public float stunBlend(float pt) {
        return Mth.lerp(pt, this.stunBlendO, this.stunBlend);
    }

    public float roarBlend(float pt) {
        return Mth.lerp(pt, this.roarBlendO, this.roarBlend);
    }

    // ---------------------------------------------------------------- misc

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (getState() == STUN) amount *= 1.5F; // the dazed boss is easier to hurt
        return super.hurt(source, amount);
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        this.bossEvent.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        this.bossEvent.removePlayer(player);
    }

    @Override
    public void setCustomName(Component name) {
        super.setCustomName(name);
        this.bossEvent.setName(this.getDisplayName());
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Enraged", isEnraged());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.getBoolean("Enraged")) {
            this.entityData.set(ENRAGED, true);
            applyEnrage();
        }
        if (this.hasCustomName()) {
            this.bossEvent.setName(this.getDisplayName());
        }
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public boolean canChangeDimensions() {
        return false;
    }

    @Override
    public boolean canBeLeashed(Player player) {
        return false;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.RAVAGER_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.RAVAGER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.RAVAGER_DEATH;
    }

    @Override
    protected void playStepSound(net.minecraft.core.BlockPos pos, BlockState state) {
        this.playSound(SoundEvents.RAVAGER_STEP, 0.7F, 0.8F);
    }

    // ---------------------------------------------------------------- GeckoLib

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 0, state -> {
            state.getController().setAnimation(BLANK);
            return PlayState.CONTINUE;
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }
}
