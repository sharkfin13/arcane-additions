package com.arcane.additions.anime;

import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.resources.ResourceLocation;
import com.arcane.additions.ArcaneAdditions;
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
        // only the jutsu that leave a blast behind: a plain thrown ball or weapon must not sound like one
        if (!kind.isEmpty()) sl.playSound(null, at.x, at.y, at.z, SoundEvent.createVariableRangeEvent(new ResourceLocation(ArcaneAdditions.MODID, "shuriken_burst")),
                SoundSource.PLAYERS, 3.0F, kind.equals("bijuuvortex") ? 0.8F : 1.0F);
        if (kind.equals("vortex") || kind.equals("bijuuvortex")) {
            // Rasenshuriken: a ball of countless wind blades that keeps cutting and damages the chakra network
            carve(x, sl, at, radius / 3);
            show(x, sl, kind.equals("vortex") ? "shurikenstorm" : "bijuustorm", at, radius, 72);
            int[] age = {0};
            HeroHandler.add(sl, s -> {
                if (!x.c.isAlive() || age[0] >= 60) return true;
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

    /** The Rasengan lands: the ball bursts into a spiral and, near the ground, carves it. Looks only. */
    static void impact(HeroHandler.Ctx x, ServerLevel sl, Vec3 at, double scale) {
        show(x, sl, "rasenburst", at, scale, 36);
        sl.playSound(null, at.x, at.y, at.z, SoundEvent.createVariableRangeEvent(new ResourceLocation(ArcaneAdditions.MODID, "rasengan_burst")),
                SoundSource.PLAYERS, 2.0F, scale > 1.2 ? 0.8F : 1.0F);
        carve(x, sl, at, scale);
    }

    private static void carve(HeroHandler.Ctx x, ServerLevel sl, Vec3 at, double scale) {
        BlockHitResult floor = sl.clip(new ClipContext(at.add(0, 0.5, 0), at.add(0, -2.5 - scale, 0),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, x.c));
        if (floor.getType() == HitResult.Type.BLOCK) show(x, sl, "groundspiral", floor.getLocation().add(0, 0.02, 0), scale, 80);
    }

    private static void show(HeroHandler.Ctx x, ServerLevel sl, String kind, Vec3 at, double size, int ticks) {
        FxModel fx = new FxModel();
        int[] age = {0};
        HeroHandler.add(sl, s -> {
            if (age[0]++ >= ticks) return true;
            fx.draw(s, kind, at, size, new Vec3(0, 0, 1), x.e, null);
            return false;
        });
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

    /** Shadow jutsu: the shadow runs along the ground from the user to everyone already chosen. */
    /** One of our own sounds (tools/gen_sfx.py), heard from the caster. */
    static void sfx(HeroHandler.Ctx x, String name, double volume, double pitch) {
        SoundEvent sound = SoundEvent.createVariableRangeEvent(new ResourceLocation(ArcaneAdditions.MODID, name));
        x.sl.playSound(null, x.c.getX(), x.c.getY(), x.c.getZ(), sound, SoundSource.PLAYERS, (float) volume, (float) pitch);
    }

    static void stay(HeroHandler.Ctx x, double seconds, String kind, double size) {
        Vec3 at = x.c.position();
        Vec3 look = x.c.getLookAngle().multiply(1, 0, 1);
        FxModel fx = new FxModel();
        int[] age = {0};
        int n = (int) (seconds * 20);
        HeroHandler.add(x.sl, s -> {
            if (age[0]++ >= n) return true;
            fx.draw(s, kind, at, size, look, x.e, null);
            return false;
        });
    }

    static void shadow(HeroHandler.Ctx x, double seconds, double dps) {
        line(x, seconds, dps, "shadowline");
    }

    /** Something that stretches from the user to everyone already chosen. */
    static void line(HeroHandler.Ctx x, double seconds, double dps, String kind) {
        Vec3 from = x.c.position();
        if (kind.equals("shadowline")) x.sl.playSound(null, BlockPos.containing(from), SoundEvents.SOUL_ESCAPE, SoundSource.PLAYERS, 2.0F, 0.6F);
        for (LivingEntity t : x.hit) {
            Vec3 d = t.position().subtract(from).multiply(1, 0, 1);
            if (d.length() < 0.5) continue;
            FxModel fx = new FxModel();
            int[] age = {0};
            int n = (int) (seconds * 20);
            HeroHandler.add(x.sl, s -> {
                if (!t.isAlive() || age[0]++ >= n) return true;
                if (dps > 0 && age[0] % 10 == 0) HeroHandler.damage(x, t, dps);
                fx.draw(s, kind, from, d.length(), d, x.e, null);
                return false;
            });
        }
    }

    /** The Lotus: kick the target into the air, wrap it in bandages and drive it into the ground. */
    static void renge(HeroHandler.Ctx x, double range, double mult, double height) {
        LivingEntity t = HeroHandler.aimed(x.c, range);
        if (t == null) return;
        FxModel wrap = new FxModel();
        int[] age = {0};
        double up = 0.22 * height;
        x.sl.playSound(null, BlockPos.containing(t.position()), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 2.0F, 0.6F);
        HeroHandler.add(x.sl, s -> {
            if (!t.isAlive() || !x.c.isAlive()) return true;
            int a = age[0]++;
            x.c.fallDistance = 0;
            if (a < 10) {
                HeroHandler.push(t, new Vec3(0, up, 0));
                Vec3 to = t.position().subtract(x.c.position());
                HeroHandler.push(x.c, new Vec3(to.x * 0.3, up * 1.05, to.z * 0.3));
            } else if (a < 16) {
                HeroHandler.push(t, new Vec3(0, 0.08, 0));
                HeroHandler.push(x.c, new Vec3(0, 0.08, 0));
                t.setYRot(t.getYRot() + 60);
                t.setYBodyRot(t.getYRot());
            } else {
                HeroHandler.push(t, new Vec3(0, -1.8, 0));
                if (a < 20) HeroHandler.push(x.c, new Vec3(0, -0.9, 0));
                t.fallDistance = 0;
            }
            if (a >= 8) wrap.draw(s, "bandage", t.position(), 1.0, new Vec3(0, 0, 1), x.e, t);
            if (a >= 18 && (t.onGround() || a >= 40)) {
                HeroHandler.damage(x, t, mult);
                s.sendParticles(ParticleTypes.EXPLOSION, t.getX(), t.getY() + 0.5, t.getZ(), 6, 1, 0.3, 1, 0);
                s.sendParticles(ParticleTypes.CLOUD, t.getX(), t.getY() + 0.2, t.getZ(), 60, 1.5, 0.2, 1.5, 0.2);
                s.playSound(null, BlockPos.containing(t.position()), SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 1.5F, 1.2F);
                return true;
            }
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
