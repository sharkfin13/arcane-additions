package com.arcane.additions.anime;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Jutsu that behave differently from the common ball / aura / mark. Nothing here changes blocks. */
final class HeroArts {
    private HeroArts() {}

    /** What stays behind where a ball burst. */
    static void after(HeroHandler.Ctx x, ServerLevel sl, Vec3 at, String kind, double radius, double mult) {
        if (kind.equals("vortex")) {
            // Rasenshuriken: a ball of countless wind blades that keeps cutting and damages the chakra network
            FxModel fx = new FxModel();
            int[] age = {0};
            HeroHandler.add(sl, s -> {
                if (!x.c.isAlive() || age[0] >= 60) return true;
                fx.draw(s, "vortex", at, radius, new Vec3(0, 0, 1), x.e, null);
                for (LivingEntity t : HeroHandler.enemies(s, x.c, at, radius)) {
                    Vec3 in = at.subtract(t.position());
                    HeroHandler.push(t, in.scale(0.08));
                    if (age[0] % 5 == 0) {
                        t.invulnerableTime = 0;
                        HeroHandler.damage(x, t, mult * 0.05);
                        t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 1), x.c);
                        t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 1), x.c);
                    }
                }
                if (age[0] % 4 == 0) s.playSound(null, at.x, at.y, at.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.7F, 1.6F);
                age[0]++;
                return false;
            });
        } else if (kind.equals("blast")) {
            // Bijuudama: a huge dome swells out of the impact
            FxModel fx = new FxModel();
            int[] age = {0};
            sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y, at.z, 2, 1, 0.5, 1, 0);
            sl.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 3.0F, 0.6F);
            HeroHandler.add(sl, s -> {
                if (age[0]++ >= 24) return true;
                fx.draw(s, "dome", at, radius * 1.2, new Vec3(0, 0, 1), x.e, null);
                return false;
            });
        }
    }

    /** Something hit by the Rasengan is spun around as it flies. */
    static void spin(ServerLevel sl, LivingEntity t) {
        int[] age = {0};
        HeroHandler.add(sl, s -> {
            if (!t.isAlive() || age[0]++ >= 16) return true;
            float yaw = t.getYRot() + 50;
            t.setYRot(yaw);
            t.setYBodyRot(yaw);
            t.setYHeadRot(yaw);
            s.sendParticles(ParticleTypes.CLOUD, t.getX(), t.getY() + 1, t.getZ(), 3, 0.3, 0.3, 0.3, 0.02);
            return false;
        });
    }

    private static Vec3 aimPoint(LivingEntity c, double range) {
        Vec3 from = c.getEyePosition();
        HitResult hit = c.level().clip(new ClipContext(from, from.add(c.getLookAngle().scale(range)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, c));
        Vec3 to = hit.getLocation();
        LivingEntity t = HeroHandler.aimed(c, range);
        return t != null ? t.position() : to;
    }

    /** A bolt that only looks and sounds: no fire, no damage. */
    private static void flash(ServerLevel sl, Vec3 at) {
        LightningBolt b = EntityType.LIGHTNING_BOLT.create(sl);
        if (b == null) return;
        b.moveTo(at.x, at.y, at.z);
        b.setVisualOnly(true);
        sl.addFreshEntity(b);
    }

    /** Kirin: storm clouds gather, then a beast of lightning falls from them. */
    static void kirin(HeroHandler.Ctx x, double range, double mult) {
        Vec3 at = aimPoint(x.c, range);
        FxModel cloud = new FxModel(), beast = new FxModel();
        int[] age = {0};
        HeroHandler.add(x.sl, s -> {
            if (!x.c.isAlive()) return true;
            int a = age[0]++;
            Vec3 sky = at.add(0, 16, 0);
            if (a < 56) cloud.draw(s, "cloud", sky, 6.0, new Vec3(0, 0, 1), x.e, null);
            if (a < 40 && a % 10 == 0) {
                s.playSound(null, at.x, at.y, at.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 1.2F, 0.6F + a * 0.01F);
                s.sendParticles(ParticleTypes.ELECTRIC_SPARK, sky.x, sky.y, sky.z, 80, 3, 0.4, 3, 0.2);
            }
            if (a >= 40 && a <= 48) {
                double h = 14 * (1 - (a - 40) / 8.0);
                beast.draw(s, "kirin", at.add(0, h, 0), 1.6, new Vec3(0, -0.8, 0.6), x.e, null);
            }
            if (a == 48) {
                for (int i = 0; i < 3; i++) flash(s, at.add((i - 1) * 2.0, 0, (i % 2) * 2.0 - 1));
                for (LivingEntity t : HeroHandler.enemies(s, x.c, at, 6)) {
                    HeroHandler.damage(x, t, mult);
                    t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 6), x.c);
                }
                s.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 1, at.z, 300, 3, 1, 3, 0.6);
                s.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 1, at.z, 8, 2, 0.5, 2, 0);
            }
            return a >= 60;
        });
    }

    /** Chibaku Tensei: a black core rises, pulls everything up to it and wraps it in a moon of rock. */
    static void chibaku(HeroHandler.Ctx x, double range, double mult, double radius) {
        Vec3 ground = aimPoint(x.c, range);
        Vec3 core = ground.add(0, 10, 0);
        FxModel fx = new FxModel();
        int[] age = {0};
        x.sl.playSound(null, BlockPos.containing(ground), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 2.0F, 0.5F);
        HeroHandler.add(x.sl, s -> {
            if (!x.c.isAlive()) return true;
            int a = age[0]++;
            Vec3 at = a < 20 ? ground.add(0, 1.5 + a * 0.425, 0) : core;
            fx.draw(s, "chibaku", at, 3.5, new Vec3(0, 0, 1), x.e, null);
            if (a >= 20) {
                for (LivingEntity t : HeroHandler.enemies(s, x.c, core, radius + 8)) {
                    if (t.position().subtract(ground).horizontalDistance() > radius) continue;
                    Vec3 in = core.subtract(t.getBoundingBox().getCenter());
                    HeroHandler.push(t, in.length() < 1 ? Vec3.ZERO : in.normalize().scale(Math.min(0.6, in.length() * 0.2)));
                    t.fallDistance = 0;
                }
            }
            if (a % 4 == 0) s.sendParticles(ParticleTypes.ASH, ground.x, ground.y + 0.5, ground.z, 60, radius * 0.5, 0.3, radius * 0.5, 0.1);
            if (a % 20 == 0) s.playSound(null, BlockPos.containing(core), SoundEvents.GRAVEL_BREAK, SoundSource.PLAYERS, 2.0F, 0.5F);
            if (a >= 110) {
                for (LivingEntity t : HeroHandler.enemies(s, x.c, core, 6)) HeroHandler.damage(x, t, mult);
                s.sendParticles(ParticleTypes.EXPLOSION_EMITTER, core.x, core.y, core.z, 2, 1, 1, 1, 0);
                s.playSound(null, BlockPos.containing(core), SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 2.0F, 0.7F);
                return true;
            }
            return false;
        });
    }
}
