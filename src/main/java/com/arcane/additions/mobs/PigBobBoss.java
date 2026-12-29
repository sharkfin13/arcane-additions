package com.arcane.additions.mobs;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;

/** Pig Bob, Overlord of the End: three sword cuts, a dash, the vortex, sword waves and a step behind the target. */
public class PigBobBoss extends BossMob {
    public static final int SLASH = 1, DASH = 2, VORTEX = 3, WAVE = 4, WARP = 5;
    private Vec3 dashDir = Vec3.ZERO;
    private final Set<Integer> dashed = new HashSet<>();
    private int last;

    public PigBobBoss(EntityType<? extends PigBobBoss> type, Level level) {
        super(type, level, BossEvent.BossBarColor.PURPLE);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return bossAttributes(0.31);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected void choose(LivingEntity target, double distance) {
        int roll = this.random.nextInt(100);
        int pick;
        if (distance <= 5) pick = roll < 60 ? SLASH : roll < 80 ? VORTEX : WARP;
        else if (distance <= 16) pick = roll < 35 ? DASH : roll < 60 ? WAVE : roll < 80 ? VORTEX : WARP;
        else pick = roll < 50 ? WARP : roll < 75 ? WAVE : DASH;
        if (pick == this.last && pick != SLASH) pick = DASH;
        this.last = pick;
        start(pick);
    }

    private void cut(float times, double push) {
        Vec3 front = this.position().add(forward().scale(2.8));
        for (LivingEntity v : foes(front, 3.2)) strike(v, damage(times), this.position(), push, 0.35);
        particles(ParticleTypes.SWEEP_ATTACK, front.add(0, 1.8, 0), 5, 1.4, 0.3, 0.0);
        particles(ParticleTypes.DRAGON_BREATH, front.add(0, 1.2, 0), 20, 1.6, 0.4, 0.03);
        this.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 2.5F, 0.6F);
    }

    @Override
    protected void attack(int action, int t, LivingEntity target) {
        switch (action) {
            case SLASH -> {
                if (target != null && (t < 8 || t > 13 && t < 18 || t > 24 && t < 30)) face(target.position(), 30.0F);
                if (t == 10 || t == 20 || t == 34) {
                    Vec3 step = forward().scale(0.6);
                    this.setDeltaMovement(step.x, this.getDeltaMovement().y, step.z);
                    cut(t == 34 ? 1.1F : 0.7F, t == 34 ? 1.6 : 0.3);
                }
                if (t >= 46) finish(25);
            }
            case DASH -> {
                if (t < 16) {
                    if (target != null) {
                        face(target.position(), 30.0F);
                        this.dashDir = new Vec3(target.getX() - this.getX(), 0, target.getZ() - this.getZ()).normalize();
                    }
                    particles(ParticleTypes.PORTAL, this.position().add(0, 1.5, 0), 12, 0.8, 1.0, 0.5);
                    this.dashed.clear();
                } else {
                    Vec3 ahead = this.position().add(this.dashDir.scale(2.0));
                    boolean drop = !hasGround(new Vec3(ahead.x, this.getY(), ahead.z));
                    if (!drop) this.setDeltaMovement(this.dashDir.x * 1.1, this.getDeltaMovement().y, this.dashDir.z * 1.1);
                    this.hasImpulse = true;
                    for (LivingEntity v : foes(this.position(), 2.6)) {
                        if (this.dashed.add(v.getId())) strike(v, damage(1.2F), this.position(), 1.4, 0.6);
                    }
                    particles(ParticleTypes.DRAGON_BREATH, this.position().add(0, 1.2, 0), 12, 0.6, 0.8, 0.02);
                    if (drop || t >= 30 || t > 20 && this.horizontalCollision) finish(30);
                }
            }
            case VORTEX -> {
                if (t == 1) this.playSound(SoundEvents.ENDERMAN_SCREAM, 2.5F, 0.5F);
                if (t <= 40) {
                    for (LivingEntity v : foes(this.position(), 16.0)) {
                        Vec3 in = this.position().subtract(v.position());
                        if (in.horizontalDistanceSqr() < 4.0) continue;
                        Vec3 pull = new Vec3(in.x, 0, in.z).normalize().scale(0.11);
                        v.push(pull.x, 0, pull.z);
                        v.hurtMarked = true;
                    }
                    for (int k = 0; k < 3; k++) {
                        double r = 16.0 - ((t * 0.5 + k * 5) % 15.0);
                        double a = t * 0.3 + k * 2.1;
                        particles(ParticleTypes.DRAGON_BREATH, this.position().add(Math.cos(a) * r, 1.0, Math.sin(a) * r), 4, 0.15, 0.15, 0.01);
                    }
                    if (t % 8 == 0) ring(ParticleTypes.WITCH, this.position(), 7.0, 48);
                }
                if (t == 52) burst(this.position(), 7.0, damage(1.3F), 2.0, 0.8);
                if (t >= 70) finish(45);
            }
            case WAVE -> {
                if (target != null && t < 14) face(target.position(), 30.0F);
                if (t == 18) {
                    this.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 3.0F, 0.4F);
                    float[] spread = isEnraged() ? new float[]{-28.0F, 0.0F, 28.0F} : new float[]{0.0F};
                    for (float s : spread) {
                        Vec3 dir = Vec3.directionFromRotation(0, this.getYRot() + s);
                        for (int i = 1; i <= 8; i++) {
                            Vec3 at = this.position().add(dir.scale(1.0 + i * 2.4));
                            zone(floor(at.x, this.getY(), at.z), 1.8, 4 + i * 3, damage(1.0F), false);
                        }
                    }
                }
                if (t >= 46) finish(30);
            }
            case WARP -> {
                if (t == 1) this.playSound(SoundEvents.ENDERMAN_TELEPORT, 2.0F, 0.6F);
                if (t < 12) particles(ParticleTypes.PORTAL, this.position().add(0, 1.8, 0), 25, 0.8, 1.2, 0.8);
                if (t == 12 && target != null) {
                    Vec3 behind = target.position().subtract(Vec3.directionFromRotation(0, target.getYRot()).scale(3.0));
                    Vec3 to = floor(behind.x, target.getY(), behind.z);
                    if (Math.abs(to.y - target.getY()) <= 3.0 && hasGround(to)
                            && this.level().noCollision(this, this.getBoundingBox().move(to.subtract(this.position())))) {
                        this.teleportTo(to.x, to.y, to.z);
                        this.playSound(SoundEvents.ENDERMAN_TELEPORT, 2.0F, 0.9F);
                    }
                    face(target.position(), 360.0F);
                }
                if (t >= 16) {
                    // the cut that follows has its own wind up, so there is time to step away
                    start(SLASH);
                }
            }
            default -> finish(20);
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.HOGLIN_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.HOGLIN_HURT;
    }
}
