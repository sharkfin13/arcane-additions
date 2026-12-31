package com.arcane.additions.mobs;

import com.arcane.additions.compat.EpicFightHooks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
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
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * What the three big bosses share: the boss bar, an attack state that is synced to the client (the model moves from it),
 * delayed warning circles on the ground, and their strength. A boss is worth EFFECTIVE_HEALTH, twenty Labyrinth Minotaurs:
 * vanilla caps the max health attribute at 1024, so incoming damage is scaled down to match instead. No attack breaks
 * blocks, only players, their pets and whatever it is fighting are hit, and a boss that is left alone recovers
 * completely (nothing carries over to the next fight).
 */
public abstract class BossMob extends Monster implements GeoEntity {
    public static final int IDLE = 0;
    public static final float EFFECTIVE_HEALTH = 64000.0F;
    public static final double DAMAGE = 1400.0;
    private static final int FORGET = 600;

    private static final EntityDataAccessor<Integer> ACTION =
            SynchedEntityData.defineId(BossMob.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ACTION_TICKS =
            SynchedEntityData.defineId(BossMob.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> ENRAGED =
            SynchedEntityData.defineId(BossMob.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> ENGAGED =
            SynchedEntityData.defineId(BossMob.class, EntityDataSerializers.BOOLEAN);
    private static final RawAnimation BLANK = RawAnimation.begin().thenLoop("blank");

    protected final ServerBossEvent bossEvent;
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final List<Zone> zones = new ArrayList<>();
    protected int cooldown = 40;
    private int lonely;

    /** A circle on the ground that goes off after a while: the warning the player can step out of. */
    private static final class Zone {
        final Vec3 center;
        final double radius;
        final float damage;
        final boolean falling;
        int left;

        Zone(Vec3 center, double radius, int delay, float damage, boolean falling) {
            this.center = center;
            this.radius = radius;
            this.left = delay;
            this.damage = damage;
            this.falling = falling;
        }
    }

    protected BossMob(EntityType<? extends BossMob> type, Level level, BossEvent.BossBarColor color) {
        super(type, level);
        this.xpReward = 2000;
        this.setMaxUpStep(1.6F);
        this.bossEvent = new ServerBossEvent(type.getDescription(), color, BossEvent.BossBarOverlay.NOTCHED_10);
    }

    protected static AttributeSupplier.Builder bossAttributes(double speed) {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, EFFECTIVE_HEALTH)
                .add(Attributes.ATTACK_DAMAGE, DAMAGE)
                .add(Attributes.MOVEMENT_SPEED, speed)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.ARMOR, 8.0)
                .add(Attributes.FOLLOW_RANGE, 48.0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.6));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 16.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(ACTION, IDLE);
        this.entityData.define(ACTION_TICKS, 0);
        this.entityData.define(ENRAGED, false);
        this.entityData.define(ENGAGED, false);
    }

    public int getAction() {
        return this.entityData.get(ACTION);
    }

    public int getActionTicks() {
        return this.entityData.get(ACTION_TICKS);
    }

    public boolean isEnraged() {
        return this.entityData.get(ENRAGED);
    }

    /** Whether it has had a fight (it then no longer despawns). */
    public boolean isEngaged() {
        return this.entityData.get(ENGAGED);
    }

    protected void start(int action) {
        this.entityData.set(ACTION, action);
        this.entityData.set(ACTION_TICKS, 0);
        this.getNavigation().stop();
        EpicFightHooks.bossAction(this, action);
    }

    protected void finish(int rest) {
        this.cooldown = isEnraged() ? rest / 2 : rest;
        start(IDLE);
    }

    // ---------------------------------------------------------------- what each boss does

    /** Called while it has a target and is between attacks. */
    protected abstract void choose(LivingEntity target, double distance);

    /** One tick of the running attack; t counts from 1. */
    protected abstract void attack(int action, int t, LivingEntity target);

    protected void onEnrage() {
    }

    protected void onReset() {
    }

    protected double chaseDistance() {
        return this.getBbWidth() * 0.5 + 2.0;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        this.bossEvent.setProgress(this.getHealth() / this.getMaxHealth());
        this.bossEvent.setVisible(isEngaged());
        tickZones();
        holdPlayers();
        LivingEntity target = this.getTarget();
        if (target != null && (!target.isAlive() || target instanceof Player p && (p.isCreative() || p.isSpectator()))) {
            this.setTarget(null);
            target = null;
        }
        if (target != null) {
            this.lonely = 0;
            this.entityData.set(ENGAGED, true);
        } else if (isEngaged() && ++this.lonely == FORGET) {
            reset();
        }
        if (!isEnraged() && this.getHealth() < this.getMaxHealth() * 0.5F) {
            this.entityData.set(ENRAGED, true);
            this.playSound(SoundEvents.ENDER_DRAGON_GROWL, 3.0F, 0.9F);
            onEnrage();
        }
        int action = getAction();
        if (action != IDLE) {
            int t = getActionTicks() + 1;
            this.entityData.set(ACTION_TICKS, t);
            if (t > 200) {
                finish(20);
                return;
            }
            attack(action, t, target);
            return;
        }
        if (this.cooldown > 0) this.cooldown--;
        if (target == null) return;
        this.getLookControl().setLookAt(target, 30.0F, 30.0F);
        double distance = horizontalDistance(target.position());
        if (distance > chaseDistance()) {
            if (this.tickCount % 5 == 0) this.getNavigation().moveTo(target, isEnraged() ? 1.35 : 1.1);
        } else {
            this.getNavigation().stop();
            face(target.position(), 15.0F);
        }
        if (this.cooldown <= 0) choose(target, distance);
    }

    /** While it is fighting, the players around it cannot teleport away. */
    private void holdPlayers() {
        if (!isEngaged() || !(this.level() instanceof ServerLevel sl)) return;
        for (ServerPlayer p : sl.players()) {
            if (p.distanceToSqr(this) <= BossTpLock.RANGE * BossTpLock.RANGE) BossTpLock.hold(p);
        }
    }

    private void reset() {
        this.zones.clear();
        this.entityData.set(ENRAGED, false);
        this.removeAllEffects();
        this.setHealth(this.getMaxHealth());
        this.cooldown = 40;
        start(IDLE);
        onReset();
        this.entityData.set(ENGAGED, false);
        this.setPersistenceRequired();
    }

    // ---------------------------------------------------------------- helpers

    protected double horizontalDistance(Vec3 p) {
        double dx = p.x - this.getX(), dz = p.z - this.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    protected void face(Vec3 p, float maxStep) {
        float want = (float) (Mth.atan2(p.z - this.getZ(), p.x - this.getX()) * (180.0 / Math.PI)) - 90.0F;
        float y = Mth.approachDegrees(this.getYRot(), want, maxStep);
        this.setYRot(y);
        this.yBodyRot = y;
        this.yHeadRot = y;
    }

    protected Vec3 forward() {
        return Vec3.directionFromRotation(0, this.getYRot());
    }

    protected float damage(float times) {
        return (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE) * times;
    }

    private boolean isFoe(LivingEntity e) {
        if (e == this || !e.isAlive() || e instanceof BossMob) return false;
        if (e instanceof Player p) return !p.isCreative() && !p.isSpectator();
        if (e instanceof TamableAnimal pet && pet.getOwner() instanceof Player) return true;
        return e == this.getTarget() || e == this.getLastHurtByMob();
    }

    protected List<LivingEntity> foes(Vec3 center, double radius) {
        AABB box = new AABB(center, center).inflate(radius + 2.0, radius + 2.0, radius + 2.0);
        return this.level().getEntitiesOfClass(LivingEntity.class, box, e -> isFoe(e)
                && e.position().distanceTo(center) <= radius + e.getBbWidth() * 0.5 + 1.0);
    }

    /** Hits one foe and throws it away from a point. */
    protected void strike(LivingEntity v, float amount, Vec3 from, double push, double up) {
        v.invulnerableTime = 0;
        if (!v.hurt(this.damageSources().mobAttack(this), amount)) return;
        Vec3 d = new Vec3(v.getX() - from.x, 0, v.getZ() - from.z);
        d = d.lengthSqr() < 1.0E-4 ? forward() : d.normalize();
        v.push(d.x * push, up, d.z * push);
        v.hurtMarked = true;
    }

    protected void burst(Vec3 center, double radius, float amount, double push, double up) {
        for (LivingEntity v : foes(center, radius)) strike(v, amount, this.position(), push, up);
        particles(ParticleTypes.EXPLOSION, center.add(0, 0.4, 0), (int) Math.max(1, radius), radius * 0.4, 0.2, 0.0);
        ring(ParticleTypes.POOF, center, radius, (int) (radius * 8));
        this.level().playSound(null, center.x, center.y, center.z, SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 1.6F, 0.7F);
    }

    protected void particles(ParticleOptions type, Vec3 at, int count, double spread, double height, double speed) {
        if (this.level() instanceof ServerLevel sl) {
            sl.sendParticles(type, at.x, at.y, at.z, count, spread, height, spread, speed);
        }
    }

    /** A clean circle of particles. */
    protected void ring(ParticleOptions type, Vec3 center, double radius, int points) {
        for (int i = 0; i < points; i++) {
            double a = Math.PI * 2.0 * i / points;
            particles(type, center.add(Math.cos(a) * radius, 0.15, Math.sin(a) * radius), 1, 0, 0, 0);
        }
    }

    /** The floor under a point (terrain is only read, never changed). */
    protected Vec3 floor(double x, double y, double z) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, y + 3, z);
        for (int i = 0; i < 16; i++) {
            if (!this.level().getBlockState(pos.below()).getCollisionShape(this.level(), pos.below()).isEmpty()
                    && this.level().getBlockState(pos).getCollisionShape(this.level(), pos).isEmpty()) {
                return new Vec3(x, pos.getY(), z);
            }
            pos.move(0, -1, 0);
        }
        return new Vec3(x, y, z);
    }

    /** Whether there is anything to stand on a few blocks under a point (not over the void or a long drop). */
    protected boolean hasGround(Vec3 p) {
        BlockPos pos = BlockPos.containing(p.x, p.y + 0.5, p.z);
        for (int i = 0; i < 5; i++) {
            if (!this.level().getBlockState(pos.below(i)).getCollisionShape(this.level(), pos.below(i)).isEmpty()) return true;
        }
        return false;
    }

    protected void zone(Vec3 center, double radius, int delay, float amount, boolean falling) {
        this.zones.add(new Zone(center, radius, delay, amount, falling));
    }

    private void tickZones() {
        for (Iterator<Zone> it = this.zones.iterator(); it.hasNext(); ) {
            Zone z = it.next();
            z.left--;
            if (z.left % 4 == 0) ring(ParticleTypes.WITCH, z.center, z.radius, (int) (z.radius * 8));
            if (z.falling) particles(ParticleTypes.DRAGON_BREATH, z.center.add(0, z.left * 0.6, 0), 8, 0.2, 0.2, 0.01);
            if (z.left <= 0) {
                burst(z.center, z.radius, z.damage, 0.8, 0.6);
                it.remove();
            }
        }
    }

    // ---------------------------------------------------------------- toughness and persistence

    @Override
    protected float getDamageAfterMagicAbsorb(DamageSource source, float amount) {
        float left = super.getDamageAfterMagicAbsorb(source, amount);
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return left;
        return left * (this.getMaxHealth() / EFFECTIVE_HEALTH);
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return source.is(DamageTypes.IN_WALL) || super.isInvulnerableTo(source);
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Engaged", isEngaged());
        tag.putBoolean("Enraged", isEnraged());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.entityData.set(ENGAGED, tag.getBoolean("Engaged"));
        this.entityData.set(ENRAGED, tag.getBoolean("Enraged"));
        if (isEnraged()) onEnrage();
        if (this.hasCustomName()) this.bossEvent.setName(this.getDisplayName());
    }

    @Override
    public void setCustomName(Component name) {
        super.setCustomName(name);
        this.bossEvent.setName(this.getDisplayName());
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
    public boolean removeWhenFarAway(double distance) {
        return !isEngaged();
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
    protected SoundEvent getDeathSound() {
        return SoundEvents.ENDER_DRAGON_HURT;
    }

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
