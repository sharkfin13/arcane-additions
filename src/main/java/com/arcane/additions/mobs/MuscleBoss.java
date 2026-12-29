package com.arcane.additions.mobs;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import virtuoel.pehkui.api.ScaleData;
import virtuoel.pehkui.api.ScaleTypes;

/**
 * The weak looking ordinary muscle man of the deep dark. He starts no fight: he only answers when he is hit or
 * someone comes right up to him, and apologises while he does. Below half health he stops holding back.
 */
public class MuscleBoss extends BossMob {
    public static final int SORRY = 1, FLURRY = 2, LEAP = 3, CLAP = 4, LAND = 5;
    private static final float ANGRY_SCALE = 1.7F;
    private int last;

    public MuscleBoss(EntityType<? extends MuscleBoss> type, Level level) {
        super(type, level, BossEvent.BossBarColor.GREEN);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return bossAttributes(0.3);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false,
                e -> e.distanceToSqr(this) < 36.0));
    }

    private void say(int line) {
        for (LivingEntity v : foes(this.position(), 24.0)) {
            if (v instanceof Player p) p.displayClientMessage(Component.translatable("boss.arcane_additions.muscle." + line), true);
        }
    }

    private void size(float scale) {
        ScaleData size = ScaleTypes.BASE.getScaleData(this);
        size.setScaleTickDelay(30);
        size.setTargetScale(scale);
    }

    @Override
    protected void onEnrage() {
        size(ANGRY_SCALE);
        this.bossEvent.setColor(BossEvent.BossBarColor.RED);
        if (!this.level().isClientSide && this.tickCount > 0) say(5);
    }

    @Override
    protected void onReset() {
        size(1.0F);
        this.bossEvent.setColor(BossEvent.BossBarColor.GREEN);
    }

    @Override
    protected void choose(LivingEntity target, double distance) {
        int roll = this.random.nextInt(100);
        int pick;
        if (distance <= 5) pick = roll < 40 ? SORRY : roll < 75 ? FLURRY : CLAP;
        else if (distance <= 9) pick = roll < 45 ? CLAP : LEAP;
        else pick = LEAP;
        if (pick == this.last && pick != LEAP) pick = FLURRY;
        this.last = pick;
        start(pick);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        // flinches out of the way now and then
        if (hurt && !this.level().isClientSide && getAction() == IDLE && this.onGround() && this.random.nextInt(4) == 0
                && source.getEntity() != null) {
            Vec3 away = this.position().subtract(source.getEntity().position()).normalize();
            double side = this.random.nextBoolean() ? 0.9 : -0.9;
            this.setDeltaMovement(-away.z * side, 0.25, away.x * side);
            this.hasImpulse = true;
        }
        return hurt;
    }

    @Override
    protected void attack(int action, int t, LivingEntity target) {
        Vec3 front = this.position().add(forward().scale(isEnraged() ? 1.6 * ANGRY_SCALE : 1.6));
        switch (action) {
            case SORRY -> {
                if (t == 1) say(1);
                if (target != null && t < 24) face(target.position(), 20.0F);
                if (t == 26) say(2);
                if (t == 28) {
                    for (LivingEntity v : foes(front, 2.8)) strike(v, damage(1.4F), this.position(), 3.5, 0.9);
                    particles(ParticleTypes.EXPLOSION_EMITTER, front.add(0, 1.4, 0), 1, 0, 0, 0);
                    this.playSound(SoundEvents.GENERIC_EXPLODE, 2.0F, 0.6F);
                }
                if (t >= 44) finish(30);
            }
            case FLURRY -> {
                if (t == 1) say(3);
                if (target != null) face(target.position(), t < 12 ? 30.0F : 8.0F);
                if (t >= 14 && t <= 42 && t % 4 == 2) {
                    Vec3 step = forward().scale(0.25);
                    this.setDeltaMovement(step.x, this.getDeltaMovement().y, step.z);
                    for (LivingEntity v : foes(front, 2.6)) strike(v, damage(0.25F), this.position(), 0.25, 0.1);
                    particles(ParticleTypes.CRIT, front.add(0, 1.6, 0), 14, 0.7, 0.5, 0.3);
                    this.playSound(SoundEvents.PLAYER_ATTACK_STRONG, 2.0F, 0.7F);
                }
                if (t >= 56) finish(25);
            }
            case LEAP -> {
                if (t == 1) say(4);
                if (t < 14) {
                    if (target != null) face(target.position(), 25.0F);
                } else if (t == 14) {
                    Vec3 to = target != null ? target.position().subtract(this.position()) : forward().scale(8);
                    this.setDeltaMovement(Math.max(-1.3, Math.min(1.3, to.x / 14.0)), 0.95,
                            Math.max(-1.3, Math.min(1.3, to.z / 14.0)));
                    this.hasImpulse = true;
                } else if (t > 20 && (this.onGround() || t > 60)) {
                    burst(this.position(), 6.0, damage(1.0F), 1.5, 0.8);
                    start(LAND);
                }
            }
            case LAND -> {
                if (t >= 16) finish(20);
            }
            case CLAP -> {
                if (target != null && t < 18) face(target.position(), 25.0F);
                if (t < 20 && t % 4 == 0) ring(ParticleTypes.WITCH, this.position(), 9.0, 56);
                if (t == 22) {
                    for (LivingEntity v : foes(this.position(), 9.0)) {
                        strike(v, damage(0.7F), this.position(), 1.6, 0.5);
                        v.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 1), this);
                    }
                    particles(ParticleTypes.SONIC_BOOM, front.add(0, 1.5, 0), 1, 0, 0, 0);
                    ring(ParticleTypes.CLOUD, this.position(), 4.0, 28);
                    ring(ParticleTypes.CLOUD, this.position(), 8.0, 48);
                    this.playSound(SoundEvents.GENERIC_EXPLODE, 2.5F, 1.4F);
                }
                if (t >= 40) finish(30);
            }
            default -> finish(20);
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.PLAYER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.PLAYER_DEATH;
    }
}
