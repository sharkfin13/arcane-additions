package com.arcane.additions.mobs;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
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

import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.CastType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

/**
 * The Sorceress (class AmethystWitch; the Witch of the old Shapeshift spell, as an enemy): small, takes more physical
 * damage, and fights with magic bolts from a distance. A bolt is either gathered with both hands (slower) or flung
 * from the right hand raised out to the side (quicker). Up close she pushes the target away with a burst from her palm. See MobAction for the
 * timing; the bolt leaves (and the palm lands) on the HIT tick.
 *
 * Now and then she splits: two illusions that look exactly like her appear around her, and she herself jumps to a
 * new spot among them. An illusion casts too, but its bolts only sting (1 damage); it vanishes at the first hit, after
 * 20 seconds, or when she dies, and drops nothing. And every fifth blow aimed at her (the real one) misses: she
 * teleports away instead.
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
    /** The damage of a bolt of an illusion. */
    private static final float CLONE_BOLT_DAMAGE = 1.0F;
    private static final int CLONE_LIFE = 400;

    // illusions (server side; not saved, so an illusion left in a saved world is gone at the next load)
    private boolean clone;
    private UUID ownerId;
    private int life;
    // the real one
    private int splitCooldown = 120;
    private int blowsTaken;
    /** How many times she gets back up after dying (the real one only). */
    private static final int MAX_REVIVES = 5;
    private int revives = MAX_REVIVES;
    /** Time until she may cast her big spell again. */
    private int bigCooldown = 60;
    private MagicData mobMagic;

    public AmethystWitch(EntityType<? extends AmethystWitch> type, Level level) {
        super(type, level);
        this.xpReward = 20;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 36.0)
                .add(Attributes.ATTACK_DAMAGE, 3.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.FOLLOW_RANGE, 32.0)
                ;
    }

    /** The same builder plus the attributes of Iron's Spells (spell power and so on), which the spells read from the caster. */
    public static AttributeSupplier.Builder createAttributesWithMagic() {
        AttributeSupplier.Builder b = createAttributes();
        try {
            for (Attribute a : ForgeRegistries.ATTRIBUTES.getValues()) {
                var key = ForgeRegistries.ATTRIBUTES.getKey(a);
                if (key != null && key.getNamespace().equals("irons_spellbooks")) b.add(a);
            }
        } catch (Throwable ignored) {
            // without them the big spells just fall back to the bolt
        }
        return b;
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

    public boolean isClone() {
        return clone;
    }

    /** The real one may split when no illusion of hers is around any more. */
    boolean canSplit() {
        if (clone || splitCooldown > 0) return false;
        return this.level().getEntitiesOfClass(AmethystWitch.class, this.getBoundingBox().inflate(32.0),
                w -> w.clone && this.getUUID().equals(w.ownerId)).isEmpty();
    }

    /** The two illusions appear around her and she jumps to a new spot among them. */
    private void split() {
        if (!(this.level() instanceof ServerLevel sl)) return;
        puff(sl, this.getX(), this.getY(), this.getZ());
        for (int i = 0; i < 2; i++) {
            AmethystWitch c = AddonEntities.AMETHYST_WITCH.get().create(sl);
            if (c == null) continue;
            c.clone = true;
            c.ownerId = this.getUUID();
            c.xpReward = 0;
            c.setHealth(c.getMaxHealth());
            c.moveTo(this.getX(), this.getY(), this.getZ(), this.getYRot(), this.getXRot());
            c.setTarget(this.getTarget());
            sl.addFreshEntity(c);
            c.hopNear(3.5);
            puff(sl, c.getX(), c.getY(), c.getZ());
        }
        hopNear(3.5);
        puff(sl, this.getX(), this.getY(), this.getZ());
        sl.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.HOSTILE, 1.0F, 1.0F);
        splitCooldown = 300 + this.getRandom().nextInt(120);
    }

    /** A short random teleport to a free spot around her (a few tries). */
    private boolean hopNear(double range) {
        for (int i = 0; i < 12; i++) {
            double a = this.getRandom().nextDouble() * Math.PI * 2.0;
            double r = range * (0.5 + 0.5 * this.getRandom().nextDouble());
            if (this.randomTeleport(this.getX() + Math.cos(a) * r, this.getY() + this.getRandom().nextInt(3) - 1,
                    this.getZ() + Math.sin(a) * r, false)) {
                return true;
            }
        }
        return false;
    }

    private static void puff(ServerLevel sl, double x, double y, double z) {
        sl.sendParticles(ParticleTypes.WITCH, x, y + 0.9, z, 14, 0.3, 0.5, 0.3, 0.05);
        sl.sendParticles(ParticleTypes.POOF, x, y + 0.6, z, 6, 0.25, 0.4, 0.25, 0.02);
    }

    /** An illusion is hit or its time is up: it bursts into sparkles. */
    private void vanish() {
        if (this.level() instanceof ServerLevel sl) {
            puff(sl, this.getX(), this.getY(), this.getZ());
            sl.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.HOSTILE, 0.6F, 1.6F);
        }
        this.discard();
    }

    /** Every fifth blow: she is gone before it lands, and reappears 6 to 10 blocks away. */
    private boolean dodge() {
        if (!(this.level() instanceof ServerLevel sl)) return false;
        double ox = this.getX(), oy = this.getY(), oz = this.getZ();
        for (int i = 0; i < 16; i++) {
            double a = this.getRandom().nextDouble() * Math.PI * 2.0;
            double r = 6.0 + this.getRandom().nextDouble() * 4.0;
            if (this.randomTeleport(ox + Math.cos(a) * r, oy + this.getRandom().nextInt(5) - 2, oz + Math.sin(a) * r, false)) {
                puff(sl, ox, oy, oz);
                puff(sl, this.getX(), this.getY(), this.getZ());
                sl.playSound(null, ox, oy, oz, SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1.0F, 1.5F);
                sl.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1.0F, 1.5F);
                return true;
            }
        }
        return false;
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
        if (clone) {
            Entity owner = ownerId == null ? null : ((ServerLevel) this.level()).getEntity(ownerId);
            if (++life > CLONE_LIFE || !(owner instanceof AmethystWitch o) || !o.isAlive()) {
                vanish();
                return;
            }
            if (this.getTarget() == null && o.getTarget() != null) this.setTarget(o.getTarget());
        } else {
            if (splitCooldown > 0) splitCooldown--;
            if (bigCooldown > 0) bigCooldown--;
        }
        int s = actTick();
        if (s <= 0) return;
        int type = actType();
        int hit = MobAction.hit(false, type);
        s++;
        if ((type == MobAction.W_CAST_TWO || type == MobAction.W_CAST_ONE) && s < hit && s % 2 == 0 && this.level() instanceof ServerLevel sl) {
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
            } else if (type == MobAction.W_SPLIT) {
                split();
            } else if (t != null && t.isAlive() && this.getSensing().hasLineOfSight(t)) {
                if (clone || bigCooldown > 0 || !castBigSpell(t)) castBolt(t);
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
        if (!this.level().isClientSide && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            if (clone) {
                if (source.getEntity() != null || source.getDirectEntity() != null) {
                    vanish();
                    return true;
                }
            } else if (source.getEntity() != null && this.invulnerableTime <= 10 && ++blowsTaken % 5 == 0 && dodge()) {
                return false;
            }
        }
        if (!MobDamage.isMagic(source) && MobDamage.isPhysical(source)) amount *= PHYSICAL_TAKEN;
        return super.hurt(source, amount);
    }

    @Override
    protected boolean shouldDropLoot() {
        return !clone && super.shouldDropLoot();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (clone) tag.putBoolean("AaIllusion", true);
        tag.putInt("AaRevives", revives);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("AaRevives")) revives = tag.getInt("AaRevives");
        if (tag.getBoolean("AaIllusion")) {
            clone = true; // its owner is not saved, so it vanishes on the next tick
            this.xpReward = 0;
        }
    }

    /**
     * The real one now and then casts the strongest spell of Iron's Spells, picked at random: only the spells of the
     * highest rarity (at their top level) are in the draw. Spells of this addon and spells that run for as long as
     * they are held are left out. If anything goes wrong she throws a bolt instead.
     */
    private boolean castBigSpell(LivingEntity target) {
        try {
            List<AbstractSpell> pool = new ArrayList<>();
            int best = -1;
            for (AbstractSpell s : SpellRegistry.getEnabledSpells()) {
                if (s.getSpellResource().getNamespace().equals("arcane_additions")) continue;
                if (s.getCastType() == CastType.CONTINUOUS) continue;
                int r = s.getRarity(s.getMaxLevel()).ordinal();
                if (r > best) {
                    best = r;
                    pool.clear();
                }
                if (r == best) pool.add(s);
            }
            if (mobMagic == null) mobMagic = new MagicData(true);
            for (int tries = 0; tries < 4 && !pool.isEmpty(); tries++) {
                AbstractSpell spell = pool.get(this.getRandom().nextInt(pool.size()));
                int lvl = spell.getMaxLevel();
                this.getLookControl().setLookAt(target, 30.0F, 30.0F);
                if (spell.checkPreCastConditions(this.level(), lvl, this, mobMagic)) {
                    spell.onCast(this.level(), lvl, this, CastSource.MOB, mobMagic);
                    bigCooldown = 160 + this.getRandom().nextInt(80);
                    return true;
                }
                pool.remove(spell);
            }
        } catch (Throwable ignored) {
            bigCooldown = 100; // do not try again at once
        }
        return false;
    }

    /** Dying: the real one gets back up (full health, a short moment of safety) until the revives are used up. */
    @Override
    public void die(DamageSource source) {
        if (!this.level().isClientSide && !clone && revives > 0 && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            revives--;
            this.setHealth(this.getMaxHealth());
            this.removeAllEffects();
            this.invulnerableTime = 40;
            this.level().broadcastEntityEvent(this, (byte) 35);
            hopNear(6.0);
            return;
        }
        super.die(source);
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
        target.hurt(this.damageSources().indirectMagic(this, this), clone ? CLONE_BOLT_DAMAGE : BOLT_DAMAGE);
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
            if (--cooldown <= 0 && witch.canSplit() && witch.getRandom().nextInt(3) == 0) {
                witch.start(MobAction.W_SPLIT);
                cooldown = 15 + witch.getRandom().nextInt(20);
            } else if (cooldown <= 0) {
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
