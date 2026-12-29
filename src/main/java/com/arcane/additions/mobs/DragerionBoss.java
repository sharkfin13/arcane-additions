package com.arcane.additions.mobs;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Supernova Dragerion, the boss of the Nether: bite, breath, falling stars, wing gust, leap and the supernova. */
public class DragerionBoss extends BossMob {
    public static final int BITE = 1, BREATH = 2, METEOR = 3, GUST = 4, LEAP = 5, NOVA = 6, LAND = 7;
    private int novaCooldown = 100;
    private int last;

    public DragerionBoss(EntityType<? extends DragerionBoss> type, Level level) {
        super(type, level, BossEvent.BossBarColor.PURPLE);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return bossAttributes(0.27);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected double chaseDistance() {
        return 9.0;
    }

    @Override
    protected void choose(LivingEntity target, double distance) {
        if (this.novaCooldown > 0) this.novaCooldown -= 20;
        if (isEnraged() && this.novaCooldown <= 0 && distance < 26) {
            this.novaCooldown = 400;
            start(NOVA);
            return;
        }
        int pick;
        int roll = this.random.nextInt(100);
        if (distance <= 12) pick = roll < 50 ? BITE : roll < 70 ? GUST : roll < 85 ? BREATH : METEOR;
        else if (distance <= 22) pick = roll < 40 ? BREATH : roll < 70 ? METEOR : LEAP;
        else pick = roll < 60 ? METEOR : LEAP;
        if (pick == this.last && pick != BITE) pick = METEOR;
        this.last = pick;
        start(pick);
    }

    @Override
    protected void attack(int action, int t, LivingEntity target) {
        switch (action) {
            case BITE -> {
                if (target != null && t < 12) face(target.position(), 20.0F);
                if (t == 14) {
                    Vec3 mouth = this.position().add(forward().scale(7.5));
                    for (LivingEntity v : foes(mouth, 5.5)) strike(v, damage(1.0F), this.position(), 1.2, 0.5);
                    particles(ParticleTypes.CRIT, mouth.add(0, 2.0, 0), 40, 1.0, 0.8, 0.3);
                    this.playSound(SoundEvents.PHANTOM_BITE, 3.0F, 0.5F);
                }
                if (t >= 28) finish(25);
            }
            case BREATH -> {
                if (target != null) face(target.position(), t < 18 ? 12.0F : 2.5F);
                if (t == 1) this.playSound(SoundEvents.ENDER_DRAGON_GROWL, 3.0F, 1.3F);
                if (t >= 20 && t <= 60) {
                    Vec3 mouth = this.position().add(forward().scale(8.0)).add(0, 8.5, 0);
                    Vec3 aim = target != null ? target.position().add(0, 1.0, 0).subtract(mouth).normalize() : forward();
                    Vec3 dir = new Vec3(forward().x, Math.max(-1.4, Math.min(0.3, aim.y)), forward().z).normalize();
                    for (int i = 1; i <= 20; i += 2) {
                        particles(ParticleTypes.DRAGON_BREATH, mouth.add(dir.scale(i)), 6, i * 0.09, i * 0.06, 0.02);
                    }
                    if (t % 10 == 0) {
                        for (LivingEntity v : foes(this.position(), 28.0)) {
                            Vec3 to = v.position().add(0, v.getBbHeight() * 0.5, 0).subtract(mouth);
                            if (to.length() > 21.0 || to.normalize().dot(dir) < 0.84 || !this.hasLineOfSight(v)) continue;
                            strike(v, damage(0.35F), this.position(), 0.2, 0.05);
                            v.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 2), this);
                        }
                        this.playSound(SoundEvents.FIRECHARGE_USE, 2.0F, 0.6F);
                    }
                }
                if (t >= 70) finish(40);
            }
            case METEOR -> {
                if (target != null) face(target.position(), 10.0F);
                if (t == 1) this.playSound(SoundEvents.ENDER_DRAGON_GROWL, 3.0F, 0.8F);
                if (t == 16 || isEnraged() && t == 30) {
                    for (LivingEntity v : foes(this.position(), 32.0)) {
                        zone(floor(v.getX(), v.getY(), v.getZ()), 3.0, 30, damage(0.9F), true);
                    }
                    Vec3 mid = target != null ? target.position() : this.position();
                    for (int i = 0; i < 7; i++) {
                        double a = this.random.nextDouble() * Math.PI * 2.0;
                        double r = 3.5 + this.random.nextDouble() * 7.0;
                        zone(floor(mid.x + Math.cos(a) * r, mid.y, mid.z + Math.sin(a) * r), 3.0, 30 + i * 2, damage(0.9F), true);
                    }
                }
                if (t >= 50) finish(45);
            }
            case GUST -> {
                if (t == 1) this.playSound(SoundEvents.ENDER_DRAGON_FLAP, 3.0F, 0.6F);
                if (t < 18 && t % 3 == 0) ring(ParticleTypes.WITCH, this.position(), 15.0, 64);
                if (t == 18) {
                    for (LivingEntity v : foes(this.position(), 15.0)) strike(v, damage(0.5F), this.position(), 2.8, 0.9);
                    ring(ParticleTypes.CLOUD, this.position(), 8.0, 48);
                    ring(ParticleTypes.CLOUD, this.position(), 14.0, 80);
                    this.playSound(SoundEvents.ENDER_DRAGON_FLAP, 3.0F, 1.0F);
                }
                if (t >= 34) finish(30);
            }
            case LEAP -> {
                if (t < 12) {
                    if (target != null) face(target.position(), 20.0F);
                } else if (t == 12) {
                    Vec3 to = target != null ? target.position().subtract(this.position()) : forward().scale(8);
                    double ticks = 22.0;
                    this.setDeltaMovement(Math.max(-1.3, Math.min(1.3, to.x / ticks * 1.6)), 0.95,
                            Math.max(-1.3, Math.min(1.3, to.z / ticks * 1.6)));
                    this.hasImpulse = true;
                    this.playSound(SoundEvents.ENDER_DRAGON_FLAP, 3.0F, 0.8F);
                } else if (t > 18 && (this.onGround() || t > 60)) {
                    burst(this.position(), 9.0, damage(1.0F), 1.6, 0.8);
                    start(LAND);
                }
            }
            case LAND -> {
                if (t >= 16) finish(25);
            }
            case NOVA -> {
                if (t == 1) this.playSound(SoundEvents.WITHER_SPAWN, 3.0F, 1.2F);
                if (t < 70) {
                    particles(ParticleTypes.PORTAL, this.position().add(0, 3, 0), 30, 3.0, 2.0, 0.6);
                    if (t % 5 == 0) {
                        ring(ParticleTypes.END_ROD, this.position(), 9.0, 56);
                        ring(ParticleTypes.WITCH, this.position(), 26.0, 130);
                    }
                } else if (t == 70) {
                    for (LivingEntity v : foes(this.position(), 26.0)) {
                        if (horizontalDistance(v.position()) > 9.0) strike(v, damage(1.5F), this.position(), 1.5, 0.9);
                    }
                    for (int r = 11; r <= 26; r += 5) ring(ParticleTypes.EXPLOSION, this.position(), r, r * 3);
                    this.playSound(SoundEvents.GENERIC_EXPLODE, 4.0F, 0.5F);
                }
                if (t >= 90) finish(40);
            }
            default -> finish(20);
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.ENDER_DRAGON_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(net.minecraft.world.damagesource.DamageSource source) {
        return SoundEvents.ENDER_DRAGON_HURT;
    }
}
