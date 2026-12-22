package com.arcane.additions.anime;

import com.arcane.additions.spells.HeroSpell;
import io.redspace.ironsspellbooks.damage.DamageSources;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** What the 200 hero style spells do. Server side only; nothing is kept after the effect ends. */
public class HeroHandler {
    /** Why the spell cannot be cast now (the end of a lang key), or null. */
    public static String refusal(HeroDef d, ServerPlayer p) {
        return switch (d.type()) {
            case PULL, DEBUFF -> aimed(p, 24) == null ? "no_target" : null;
            case DRAIN -> aimed(p, 16) == null ? "no_target" : null;
            default -> null;
        };
    }

    public static void cast(HeroSpell spell, HeroDef d, LivingEntity c, int level, float power) {
        if (!(c.level() instanceof ServerLevel sl)) return;
        HeroDef.Elem e = d.elem();
        ParticleOptions pt = e.particle;
        Vec3 look = c.getLookAngle();
        Vec3 eye = c.getEyePosition();
        switch (d.type()) {
            case BOLT -> {
                LivingEntity t = aimed(c, 24);
                Vec3 from = eye.add(0, -0.3, 0);
                Vec3 to;
                if (t != null) {
                    to = t.getBoundingBox().getCenter();
                } else {
                    BlockHitResult h = block(c, 24);
                    to = h != null ? h.getLocation() : from.add(look.scale(24));
                }
                line(sl, from, to, pt, 4, 0.05);
                if (t != null) hit(spell, c, t, power, level, e);
                else for (LivingEntity o : enemies(sl, c, to, 1.8)) hit(spell, c, o, power, level, e);
                sound(sl, to, e);
            }
            case BURST -> {
                LivingEntity t = aimed(c, 20);
                Vec3 at;
                if (t != null) {
                    at = t.position();
                } else {
                    BlockHitResult h = block(c, 20);
                    at = h != null ? h.getLocation() : eye.add(look.scale(10));
                }
                double r = 3 + 0.5 * level;
                puff(sl, at.add(0, 0.5, 0), pt, 80);
                sl.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.5, at.z, 3, r * 0.3, 0.3, r * 0.3, 0);
                sound(sl, at, e);
                for (LivingEntity o : enemies(sl, c, at, r)) hit(spell, c, o, power, level, e);
            }
            case CONE -> {
                for (int i = 1; i <= 6; i++) {
                    Vec3 p = eye.add(look.scale(i));
                    sl.sendParticles(pt, p.x, p.y - 0.3, p.z, 8 + i * 2, i * 0.18, i * 0.18, i * 0.18, 0.02);
                }
                sound(sl, c.position(), e);
                for (LivingEntity o : enemies(sl, c, c.position(), 7)) {
                    Vec3 to = o.getBoundingBox().getCenter().subtract(eye);
                    if (to.normalize().dot(look) < 0.55 || !c.hasLineOfSight(o)) continue;
                    if (hit(spell, c, o, power, level, e) && o.getBbHeight() < 4.0F) push(o, look.scale(0.9).add(0, 0.25, 0));
                }
            }
            case SELF_BUFF -> {
                e.buff(c, (10 + 3 * level) * 20);
                puff(sl, c.position().add(0, 1, 0), pt, 40);
                sound(sl, c.position(), e);
            }
            case AURA -> {
                double r = 4 + level;
                for (int i = 0; i < 32; i++) {
                    double a = Math.PI * 2 * i / 32;
                    sl.sendParticles(pt, c.getX() + Math.cos(a) * r * 0.7, c.getY() + 0.5, c.getZ() + Math.sin(a) * r * 0.7, 2, 0.2, 0.3, 0.2, 0.02);
                }
                sound(sl, c.position(), e);
                for (LivingEntity o : enemies(sl, c, c.position(), r)) {
                    if (hit(spell, c, o, power, level, e) && o.getBbHeight() < 4.0F) {
                        push(o, o.position().subtract(c.position()).multiply(1, 0, 1).normalize().scale(0.8).add(0, 0.2, 0));
                    }
                }
            }
            case DASH -> {
                Vec3 flat = Vec3.directionFromRotation(0, c.getYRot());
                Vec3 m = flat.scale(1.6 + 0.2 * level);
                puff(sl, c.position().add(0, 1, 0), pt, 30);
                push(c, new Vec3(m.x, 0.25, m.z));
                sound(sl, c.position(), e);
                for (LivingEntity o : enemies(sl, c, c.position().add(flat.scale(2)), 2.5)) hit(spell, c, o, power, level, e);
            }
            case PULL -> {
                LivingEntity t = aimed(c, 24);
                if (t == null) return;
                line(sl, eye.add(0, -0.3, 0), t.getBoundingBox().getCenter(), pt, 4, 0.05);
                hit(spell, c, t, power, level, e);
                if (t.getBbHeight() < 4.0F) push(t, c.position().subtract(t.position()).scale(0.3).add(0, 0.3, 0));
                sound(sl, t.position(), e);
            }
            case DEBUFF -> {
                LivingEntity t = aimed(c, 24);
                if (t == null) return;
                line(sl, eye.add(0, -0.3, 0), t.getBoundingBox().getCenter(), pt, 4, 0.05);
                puff(sl, t.position().add(0, 1, 0), pt, 40);
                t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, (4 + 2 * level) * 20, 1), c);
                t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, (4 + 2 * level) * 20, 0), c);
                e.debuff(t, c, level);
                sound(sl, t.position(), e);
            }
            case HEAL -> {
                for (LivingEntity o : sl.getEntitiesOfClass(LivingEntity.class, c.getBoundingBox().inflate(6),
                        o -> o.isAlive() && AnimeHandler.friendly(c, o))) {
                    o.heal(3 + 2 * level);
                    o.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 0));
                    puff(sl, o.position().add(0, 1, 0), ParticleTypes.HAPPY_VILLAGER, 12);
                }
                puff(sl, c.position().add(0, 1, 0), pt, 30);
                sound(sl, c.position(), e);
            }
            case BARRIER -> {
                int ticks = (6 + level) * 20;
                c.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, ticks, 2));
                c.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, ticks, 1));
                for (int i = 0; i < 24; i++) {
                    double a = Math.PI * 2 * i / 24;
                    sl.sendParticles(pt, c.getX() + Math.cos(a) * 1.3, c.getY() + 1.0, c.getZ() + Math.sin(a) * 1.3, 2, 0.1, 0.5, 0.1, 0.01);
                }
                sound(sl, c.position(), e);
            }
            case BLINK -> {
                Vec3 flat = Vec3.directionFromRotation(0, c.getYRot());
                Vec3 best = null;
                for (double dist = 1; dist <= 6 + 3 * level; dist += 1) {
                    Vec3 to = c.position().add(flat.scale(dist));
                    if (!sl.noCollision(c, c.getBoundingBox().move(to.subtract(c.position())))) break;
                    best = to;
                }
                if (best == null) return;
                puff(sl, c.position().add(0, 1, 0), pt, 30);
                c.teleportTo(best.x, best.y, best.z);
                c.fallDistance = 0;
                puff(sl, best.add(0, 1, 0), pt, 30);
                sound(sl, best, e);
            }
            case DRAIN -> {
                LivingEntity t = aimed(c, 16);
                if (t == null) return;
                line(sl, t.getBoundingBox().getCenter(), eye.add(0, -0.3, 0), pt, 4, 0.05);
                if (hit(spell, c, t, power, level, e)) c.heal(power * 0.5F);
                sound(sl, t.position(), e);
            }
        }
    }

    private static boolean hit(HeroSpell spell, LivingEntity c, LivingEntity t, float power, int level, HeroDef.Elem e) {
        if (!DamageSources.applyDamage(t, power, spell.getDamageSource(c))) return false;
        e.debuff(t, c, level);
        return true;
    }

    // ---------------------------------------------------------------- helpers

    private static List<LivingEntity> enemies(ServerLevel sl, LivingEntity c, Vec3 at, double radius) {
        return sl.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(radius),
                o -> o.isAlive() && !AnimeHandler.friendly(c, o) && o.getBoundingBox().getCenter().distanceTo(at) <= radius + 1);
    }

    private static LivingEntity aimed(LivingEntity c, double range) {
        Vec3 from = c.getEyePosition();
        HitResult wall = c.level().clip(new ClipContext(from, from.add(c.getLookAngle().scale(range)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, c));
        Vec3 to = wall.getLocation();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(c, from, to, new AABB(from, to).inflate(1),
                o -> o instanceof LivingEntity && o.isAlive() && !o.isSpectator() && !AnimeHandler.friendly(c, o),
                from.distanceToSqr(to));
        return hit == null ? null : (LivingEntity) hit.getEntity();
    }

    private static BlockHitResult block(LivingEntity c, double range) {
        Vec3 from = c.getEyePosition();
        BlockHitResult hit = c.level().clip(new ClipContext(from, from.add(c.getLookAngle().scale(range)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, c));
        return hit.getType() == HitResult.Type.BLOCK ? hit : null;
    }

    /** Throws something through the air; a player takes no fall damage from it for a moment. */
    private static void push(LivingEntity t, Vec3 motion) {
        t.setDeltaMovement(motion);
        t.hurtMarked = true;
        if (t instanceof Player) t.fallDistance = 0;
    }

    private static void line(ServerLevel sl, Vec3 from, Vec3 to, ParticleOptions type, int perBlock, double spread) {
        Vec3 step = to.subtract(from);
        int n = (int) (step.length() * perBlock) + 1;
        for (int i = 0; i <= n; i++) {
            Vec3 p = from.add(step.scale((double) i / n));
            sl.sendParticles(type, p.x, p.y, p.z, 1, spread, spread, spread, 0);
        }
    }

    private static void puff(ServerLevel sl, Vec3 at, ParticleOptions type, int count) {
        sl.sendParticles(type, at.x, at.y, at.z, count, 0.5, 0.6, 0.5, 0.08);
    }

    private static void sound(ServerLevel sl, Vec3 at, HeroDef.Elem e) {
        sl.playSound(null, at.x, at.y, at.z, e.sound, SoundSource.PLAYERS, 0.9F, 1.0F);
    }
}
