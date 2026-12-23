package com.arcane.additions.anime;

import com.arcane.additions.mobs.AddonEntities;
import com.arcane.additions.spells.HeroSpell;
import io.redspace.ironsspellbooks.damage.DamageSources;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * What the hero style spells do. A spell is a list of steps ("name:arg,arg") run one after another, for example
 * "target:14;pull:1.2;dmg:0.6". Steps that find enemies (target, bolt, beam, aoe, cone, near) fill a list of hit enemies;
 * the steps after them (dmg, fx, kb, ...) act on that list. Debuffs only ever touch enemies. Nothing is kept after a
 * spell ends except what the steps themselves last (potion effects, walls that go away, a flight that runs out).
 */
@Mod.EventBusSubscriber(modid = com.arcane.additions.ArcaneAdditions.MODID)
public class HeroHandler {
    public record Op(String name, String[] a) {
        double d(int i, double def) {
            try {
                return i < a.length ? Double.parseDouble(a[i]) : def;
            } catch (NumberFormatException e) {
                return def;
            }
        }

        String s(int i) {
            return i < a.length ? a[i] : "";
        }
    }

    private static final Map<String, List<Op>> PARSED = new ConcurrentHashMap<>();

    private static List<Op> ops(HeroDef d) {
        return PARSED.computeIfAbsent(d.id(), k -> {
            List<Op> list = new ArrayList<>();
            for (String part : d.ops().split(";")) {
                if (part.isBlank()) continue;
                int c = part.indexOf(':');
                list.add(c < 0 ? new Op(part, new String[0]) : new Op(part.substring(0, c), part.substring(c + 1).split(",")));
            }
            return list;
        });
    }

    private static class Ctx {
        ServerLevel sl;
        LivingEntity c;
        HeroSpell spell;
        int level;
        float power;
        HeroDef.Elem e;
        List<LivingEntity> hit = new ArrayList<>();
        float dealt;
    }

    private record Pending(long at, UUID caster, ResourceKey<Level> dim, HeroSpell spell, HeroDef def, int from, int level, float power, HeroDef.Elem e) {}

    private static final List<Pending> PENDING = new ArrayList<>();
    private static final Map<UUID, Long> FLY = new HashMap<>();

    /** Why the spell cannot be cast now (the end of a lang key), or null. */
    public static String refusal(HeroDef d, ServerPlayer p) {
        for (Op o : ops(d)) {
            if (o.name().equals("target") && aimed(p, o.d(0, 16)) == null) return "no_target";
            if (o.name().equals("swapally") && aimedFriend(p, o.d(0, 16)) == null) return "no_target";
        }
        return null;
    }

    public static void cast(HeroSpell spell, HeroDef d, LivingEntity c, int level, float power) {
        if (!(c.level() instanceof ServerLevel sl)) return;
        Ctx x = new Ctx();
        x.sl = sl;
        x.c = c;
        x.spell = spell;
        x.level = level;
        x.power = power;
        x.e = d.elem();
        run(x, d, 0);
    }

    private static void run(Ctx x, HeroDef d, int from) {
        List<Op> list = ops(d);
        for (int i = from; i < list.size(); i++) {
            Op o = list.get(i);
            if (o.name().equals("wait")) {
                PENDING.add(new Pending(x.sl.getGameTime() + (long) o.d(0, 5), x.c.getUUID(), x.sl.dimension(), x.spell, d, i + 1, x.level, x.power, x.e));
                return;
            }
            step(x, o);
        }
    }

    private static double secs(Ctx x, double s) {
        return s * (1 + 0.15 * (x.level - 1)) * 20;
    }

    private static void step(Ctx x, Op o) {
        ServerLevel sl = x.sl;
        LivingEntity c = x.c;
        ParticleOptions pt = x.e.particle;
        Vec3 look = c.getLookAngle();
        Vec3 eye = c.getEyePosition();
        switch (o.name()) {
            case "particle" -> x.e = HeroDef.Elem.valueOf(o.s(0));
            case "target" -> {
                LivingEntity t = aimed(c, o.d(0, 16));
                x.hit = new ArrayList<>();
                if (t != null) {
                    x.hit.add(t);
                    line(sl, eye.add(0, -0.3, 0), t.getBoundingBox().getCenter(), pt, 4, 0.05);
                    sound(sl, t.position(), x.e);
                }
            }
            case "bolt" -> {
                double range = o.d(0, 20);
                LivingEntity t = aimed(c, range);
                Vec3 to = t != null ? t.getBoundingBox().getCenter() : endPoint(c, range);
                line(sl, eye.add(0, -0.3, 0), to, pt, 4, 0.05);
                sound(sl, to, x.e);
                x.hit = new ArrayList<>();
                if (t != null) {
                    x.hit.add(t);
                    damage(x, t, o.d(1, 1.0));
                }
            }
            case "beam" -> {
                double range = o.d(0, 12);
                double width = o.d(2, 1.2);
                Vec3 end = endPoint(c, range);
                Vec3 from = eye.add(0, -0.3, 0);
                line(sl, from, end, pt, 3, width * 0.15);
                sound(sl, end, x.e);
                x.hit = new ArrayList<>();
                Vec3 dir = end.subtract(from);
                double len = dir.length();
                if (len > 0.1) {
                    Vec3 n = dir.scale(1 / len);
                    for (LivingEntity t : enemies(sl, c, from.add(dir.scale(0.5)), len / 2 + width + 1)) {
                        Vec3 rel = t.getBoundingBox().getCenter().subtract(from);
                        double along = rel.dot(n);
                        if (along < 0 || along > len + 1) continue;
                        if (rel.subtract(n.scale(along)).length() > width + t.getBbWidth() / 2) continue;
                        x.hit.add(t);
                        damage(x, t, o.d(1, 1.0));
                    }
                }
            }
            case "aoe" -> {
                double r = o.d(0, 4);
                Vec3 at;
                if (o.s(2).equals("s")) {
                    at = c.position();
                } else {
                    LivingEntity t = aimed(c, 20);
                    at = t != null ? t.position() : endPoint(c, 14);
                }
                sl.sendParticles(pt, at.x, at.y + 0.8, at.z, 60, r * 0.35, 0.5, r * 0.35, 0.05);
                for (int k = 0; k < 20; k++) {
                    double a = Math.PI * 2 * k / 20;
                    sl.sendParticles(pt, at.x + Math.cos(a) * r * 0.8, at.y + 0.3, at.z + Math.sin(a) * r * 0.8, 1, 0.1, 0.1, 0.1, 0.02);
                }
                sound(sl, at, x.e);
                x.hit = new ArrayList<>();
                for (LivingEntity t : enemies(sl, c, at, r)) {
                    x.hit.add(t);
                    damage(x, t, o.d(1, 1.0));
                }
            }
            case "cone" -> {
                double range = o.d(0, 6);
                for (int i = 1; i <= range; i += 1) {
                    Vec3 p = eye.add(look.scale(i));
                    sl.sendParticles(pt, p.x, p.y - 0.3, p.z, 5 + i, i * 0.12, i * 0.12, i * 0.12, 0.02);
                }
                sound(sl, c.position(), x.e);
                x.hit = new ArrayList<>();
                for (LivingEntity t : enemies(sl, c, c.position(), range)) {
                    Vec3 to = t.getBoundingBox().getCenter().subtract(eye);
                    if (to.length() > range + t.getBbWidth() || to.normalize().dot(look) < 0.55 || !c.hasLineOfSight(t)) continue;
                    x.hit.add(t);
                    damage(x, t, o.d(1, 1.0));
                }
            }
            case "near" -> {
                double r = o.d(0, 8);
                x.hit = new ArrayList<>(enemies(sl, c, c.position(), r));
                sl.sendParticles(pt, c.getX(), c.getY() + 0.6, c.getZ(), 40, r * 0.3, 0.4, r * 0.3, 0.03);
                sound(sl, c.position(), x.e);
            }
            case "dmg" -> {
                for (LivingEntity t : x.hit) damage(x, t, o.d(0, 1.0));
            }
            case "fx" -> {
                MobEffect m = effect(o.s(0));
                if (m == null) return;
                for (LivingEntity t : x.hit) t.addEffect(new MobEffectInstance(m, (int) secs(x, o.d(2, 5)), (int) o.d(1, 0)), c);
            }
            case "ignite" -> {
                for (LivingEntity t : x.hit) t.setSecondsOnFire((int) (o.d(0, 4) * (1 + 0.15 * (x.level - 1))));
            }
            case "kb" -> {
                for (LivingEntity t : x.hit) {
                    Vec3 away = t.position().subtract(c.position()).multiply(1, 0, 1);
                    if (away.lengthSqr() < 0.01) away = look.multiply(1, 0, 1);
                    push(t, away.normalize().scale(o.d(0, 1.0)).add(0, 0.25, 0));
                }
            }
            case "pull" -> {
                for (LivingEntity t : x.hit) {
                    Vec3 to = c.position().subtract(t.position()).multiply(1, 0, 1);
                    if (to.lengthSqr() < 0.01) continue;
                    push(t, to.normalize().scale(o.d(0, 1.0)).add(0, 0.2, 0));
                }
            }
            case "lift" -> {
                for (LivingEntity t : x.hit) push(t, new Vec3(t.getDeltaMovement().x, o.d(0, 0.6), t.getDeltaMovement().z));
            }
            case "stun" -> {
                int ticks = (int) secs(x, o.d(0, 3));
                for (LivingEntity t : x.hit) {
                    t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, 6), c);
                    t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks, 1), c);
                    t.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, ticks, 2), c);
                }
            }
            case "freeze" -> {
                int ticks = (int) secs(x, o.d(0, 4));
                for (LivingEntity t : x.hit) {
                    t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, 3), c);
                    t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks, 0), c);
                    t.setTicksFrozen(Math.max(t.getTicksFrozen(), 140));
                    sl.sendParticles(HeroDef.Elem.ICE.particle, t.getX(), t.getY() + 1, t.getZ(), 20, 0.4, 0.6, 0.4, 0.02);
                }
            }
            case "calm" -> {
                int ticks = (int) secs(x, o.d(0, 10));
                for (LivingEntity t : x.hit) {
                    if (t instanceof Mob m) {
                        m.setTarget(null);
                        m.getNavigation().stop();
                    }
                    t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, 2), c);
                }
            }
            case "drain" -> c.heal((float) (x.dealt * o.d(0, 0.5)));
            case "strip" -> {
                for (LivingEntity t : x.hit) {
                    for (MobEffectInstance m : new ArrayList<>(t.getActiveEffects())) {
                        if (m.getEffect().getCategory() == MobEffectCategory.BENEFICIAL) t.removeEffect(m.getEffect());
                    }
                }
            }
            case "execute" -> {
                for (LivingEntity t : x.hit) {
                    if (t.getHealth() <= t.getMaxHealth() * o.d(0, 0.25)) {
                        DamageSources.applyDamage(t, t.getMaxHealth() * 10, x.spell.getDamageSource(c));
                        sl.sendParticles(HeroDef.Elem.DARK.particle, t.getX(), t.getY() + 1, t.getZ(), 30, 0.4, 0.7, 0.4, 0.03);
                    }
                }
            }
            case "swapally" -> {
                LivingEntity t = aimedFriend(c, o.d(0, 16));
                if (t == null) return;
                Vec3 a = c.position();
                Vec3 b = t.position();
                sl.sendParticles(pt, a.x, a.y + 1, a.z, 20, 0.4, 0.6, 0.4, 0.04);
                sl.sendParticles(pt, b.x, b.y + 1, b.z, 20, 0.4, 0.6, 0.4, 0.04);
                c.teleportTo(b.x, b.y, b.z);
                t.teleportTo(a.x, a.y, a.z);
                sound(sl, b, x.e);
            }
            case "copyfx" -> {
                if (x.hit.isEmpty()) return;
                for (MobEffectInstance m : new ArrayList<>(x.hit.get(0).getActiveEffects())) {
                    if (m.getEffect().getCategory() == MobEffectCategory.BENEFICIAL) {
                        c.addEffect(new MobEffectInstance(m.getEffect(), Math.min(m.getDuration(), 600), m.getAmplifier()));
                    }
                }
            }
            case "stealfx" -> {
                if (x.hit.isEmpty()) return;
                LivingEntity t = x.hit.get(0);
                for (MobEffectInstance m : new ArrayList<>(t.getActiveEffects())) {
                    if (m.getEffect().getCategory() == MobEffectCategory.BENEFICIAL) {
                        c.addEffect(new MobEffectInstance(m.getEffect(), Math.min(m.getDuration(), 600), m.getAmplifier()));
                        t.removeEffect(m.getEffect());
                    }
                }
                t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 200, 1), c);
            }
            case "self" -> {
                MobEffect m = effect(o.s(0));
                if (m != null) c.addEffect(new MobEffectInstance(m, (int) secs(x, o.d(2, 10)), (int) o.d(1, 0)));
                sl.sendParticles(pt, c.getX(), c.getY() + 1, c.getZ(), 12, 0.4, 0.6, 0.4, 0.04);
                sound(sl, c.position(), x.e);
            }
            case "heal" -> c.heal((float) o.d(0, 4));
            case "healall" -> {
                for (LivingEntity t : allies(sl, c, o.d(0, 6))) {
                    t.heal((float) (o.d(1, 4) + 2 * (x.level - 1)));
                    sl.sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER, t.getX(), t.getY() + 1, t.getZ(), 10, 0.4, 0.6, 0.4, 0);
                }
                sound(sl, c.position(), x.e);
            }
            case "allyfx" -> {
                MobEffect m = effect(o.s(1));
                if (m == null) return;
                for (LivingEntity t : allies(sl, c, o.d(0, 6))) {
                    t.addEffect(new MobEffectInstance(m, (int) secs(x, o.d(3, 10)), (int) o.d(2, 0)));
                    sl.sendParticles(pt, t.getX(), t.getY() + 1, t.getZ(), 10, 0.4, 0.6, 0.4, 0.03);
                }
            }
            case "cleanse" -> {
                for (MobEffectInstance m : new ArrayList<>(c.getActiveEffects())) {
                    if (m.getEffect().getCategory() == MobEffectCategory.HARMFUL) c.removeEffect(m.getEffect());
                }
                c.clearFire();
            }
            case "dash" -> {
                Vec3 flat = Vec3.directionFromRotation(0, c.getYRot());
                double s = o.d(0, 1.2);
                sl.sendParticles(pt, c.getX(), c.getY() + 1, c.getZ(), 25, 0.4, 0.5, 0.4, 0.06);
                push(c, new Vec3(flat.x * s, 0.2, flat.z * s));
                c.fallDistance = 0;
                sound(sl, c.position(), x.e);
            }
            case "leap" -> {
                Vec3 flat = Vec3.directionFromRotation(0, c.getYRot());
                double s = o.d(0, 1.2);
                sl.sendParticles(pt, c.getX(), c.getY() + 0.3, c.getZ(), 25, 0.4, 0.2, 0.4, 0.06);
                push(c, new Vec3(flat.x * 0.35 * s, 0.3 + 0.45 * s, flat.z * 0.35 * s));
                c.fallDistance = 0;
                if (s >= 1.5) c.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 60, 0));
                sound(sl, c.position(), x.e);
            }
            case "up" -> push(c, new Vec3(c.getDeltaMovement().x, o.d(0, 1.0), c.getDeltaMovement().z));
            case "blink" -> {
                Vec3 flat = Vec3.directionFromRotation(0, c.getYRot());
                Vec3 best = null;
                for (double dist = 1; dist <= o.d(0, 8); dist += 1) {
                    Vec3 to = c.position().add(flat.scale(dist));
                    if (!sl.noCollision(c, c.getBoundingBox().move(to.subtract(c.position())))) break;
                    best = to;
                }
                if (best == null) return;
                sl.sendParticles(pt, c.getX(), c.getY() + 1, c.getZ(), 25, 0.4, 0.6, 0.4, 0.05);
                c.teleportTo(best.x, best.y, best.z);
                c.fallDistance = 0;
                sl.sendParticles(pt, best.x, best.y + 1, best.z, 25, 0.4, 0.6, 0.4, 0.05);
                sound(sl, best, x.e);
            }
            case "fly" -> {
                if (c instanceof ServerPlayer p && !p.getAbilities().instabuild && !p.isSpectator()) {
                    p.getAbilities().mayfly = true;
                    p.onUpdateAbilities();
                    FLY.put(p.getUUID(), sl.getGameTime() + (long) secs(x, o.d(0, 10)));
                    p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, (int) secs(x, o.d(0, 10)) + 100, 0));
                }
                sl.sendParticles(pt, c.getX(), c.getY() + 0.5, c.getZ(), 25, 0.5, 0.2, 0.5, 0.05);
                sound(sl, c.position(), x.e);
            }
            case "invis" -> {
                c.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, (int) secs(x, o.d(0, 10)), 0, false, false));
                sl.sendParticles(pt, c.getX(), c.getY() + 1, c.getZ(), 30, 0.4, 0.7, 0.4, 0.05);
                sound(sl, c.position(), x.e);
            }
            case "double" -> {
                List<DoubleEntity> mine = new ArrayList<>();
                for (DoubleEntity old : sl.getEntitiesOfClass(DoubleEntity.class, c.getBoundingBox().inflate(128))) {
                    if (c.getUUID().equals(old.ownerId())) mine.add(old);
                }
                while (mine.size() >= 4) mine.remove(0).discard();
                DoubleEntity d = AddonEntities.DOUBLE.get().create(sl);
                if (d == null) return;
                double a = sl.random.nextDouble() * Math.PI * 2;
                d.moveTo(c.getX() + Math.cos(a) * 1.5, c.getY(), c.getZ() + Math.sin(a) * 1.5, c.getYRot(), 0F);
                if (!sl.noCollision(d)) d.moveTo(c.getX(), c.getY(), c.getZ(), c.getYRot(), 0F);
                d.setup(c, (int) secs(x, o.d(0, 10)), x.power);
                sl.addFreshEntity(d);
                sl.sendParticles(net.minecraft.core.particles.ParticleTypes.POOF, d.getX(), d.getY() + 1, d.getZ(), 25, 0.3, 0.5, 0.3, 0.05);
                sound(sl, d.position(), x.e);
            }
            case "wall" -> {
                Block block = switch (o.s(0)) {
                    case "ice" -> Blocks.PACKED_ICE;
                    case "cement" -> Blocks.GRAY_CONCRETE;
                    case "wood" -> Blocks.OAK_PLANKS;
                    case "slime" -> Blocks.SLIME_BLOCK;
                    default -> Blocks.STONE;
                };
                int w = (int) o.d(1, 5);
                int h = (int) o.d(2, 3);
                long end = sl.getGameTime() + (long) secs(x, o.d(3, 10));
                Vec3 flat = Vec3.directionFromRotation(0, c.getYRot());
                Vec3 right = new Vec3(-flat.z, 0, flat.x);
                Vec3 base = c.position().add(flat.scale(3.0));
                TempBlocks store = TempBlocks.get(sl);
                for (int i = -(w / 2); i <= w / 2; i++) {
                    BlockPos p0 = BlockPos.containing(base.add(right.scale(i)));
                    for (int j = 0; j < h; j++) store.place(sl, p0.above(j), block, end);
                }
                sl.sendParticles(pt, base.x, base.y + 1, base.z, 40, w * 0.25, h * 0.3, 0.3, 0.03);
                sound(sl, base, x.e);
            }
            case "detect" -> {
                int ticks = (int) secs(x, o.d(1, 8));
                for (LivingEntity t : enemies(sl, c, c.position(), o.d(0, 20))) t.addEffect(new MobEffectInstance(MobEffects.GLOWING, ticks, 0), c);
                sl.sendParticles(pt, c.getX(), c.getY() + 1, c.getZ(), 30, 0.6, 0.6, 0.6, 0.02);
                sound(sl, c.position(), x.e);
            }
            case "hurtself" -> {
                float amt = (float) o.d(0, 2);
                if (c.getHealth() > amt + 1) c.hurt(sl.damageSources().magic(), amt);
            }
            default -> { }
        }
    }

    private static void damage(Ctx x, LivingEntity t, double mult) {
        if (mult <= 0) return;
        float amount = (float) (x.power * mult);
        if (DamageSources.applyDamage(t, amount, x.spell.getDamageSource(x.c))) x.dealt += amount;
    }

    private static MobEffect effect(String n) {
        return switch (n) {
            case "slow" -> MobEffects.MOVEMENT_SLOWDOWN;
            case "weak" -> MobEffects.WEAKNESS;
            case "blind" -> MobEffects.BLINDNESS;
            case "nausea" -> MobEffects.CONFUSION;
            case "poison" -> MobEffects.POISON;
            case "wither" -> MobEffects.WITHER;
            case "glow" -> MobEffects.GLOWING;
            case "levitate" -> MobEffects.LEVITATION;
            case "hunger" -> MobEffects.HUNGER;
            case "fatigue" -> MobEffects.DIG_SLOWDOWN;
            case "darkness" -> MobEffects.DARKNESS;
            case "strength" -> MobEffects.DAMAGE_BOOST;
            case "speed" -> MobEffects.MOVEMENT_SPEED;
            case "jump" -> MobEffects.JUMP;
            case "resist" -> MobEffects.DAMAGE_RESISTANCE;
            case "absorb" -> MobEffects.ABSORPTION;
            case "regen" -> MobEffects.REGENERATION;
            case "night" -> MobEffects.NIGHT_VISION;
            case "haste" -> MobEffects.DIG_SPEED;
            case "slowfall" -> MobEffects.SLOW_FALLING;
            case "dolphin" -> MobEffects.DOLPHINS_GRACE;
            case "water" -> MobEffects.WATER_BREATHING;
            case "health" -> MobEffects.HEALTH_BOOST;
            case "saturation" -> MobEffects.SATURATION;
            case "invis" -> MobEffects.INVISIBILITY;
            default -> null;
        };
    }

    // ---------------------------------------------------------------- finding things

    private static List<LivingEntity> enemies(ServerLevel sl, LivingEntity c, Vec3 at, double radius) {
        return sl.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(radius),
                o -> o.isAlive() && !AnimeHandler.friendly(c, o) && o.getBoundingBox().getCenter().distanceTo(at) <= radius + 1);
    }

    private static List<LivingEntity> allies(ServerLevel sl, LivingEntity c, double radius) {
        return sl.getEntitiesOfClass(LivingEntity.class, c.getBoundingBox().inflate(radius), o -> o.isAlive() && AnimeHandler.friendly(c, o));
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

    private static LivingEntity aimedFriend(LivingEntity c, double range) {
        Vec3 from = c.getEyePosition();
        HitResult wall = c.level().clip(new ClipContext(from, from.add(c.getLookAngle().scale(range)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, c));
        Vec3 to = wall.getLocation();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(c, from, to, new AABB(from, to).inflate(1),
                o -> o instanceof LivingEntity && o != c && o.isAlive() && !o.isSpectator() && AnimeHandler.friendly(c, o),
                from.distanceToSqr(to));
        return hit == null ? null : (LivingEntity) hit.getEntity();
    }

    private static Vec3 endPoint(LivingEntity c, double range) {
        Vec3 from = c.getEyePosition();
        BlockHitResult hit = c.level().clip(new ClipContext(from, from.add(c.getLookAngle().scale(range)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, c));
        return hit.getType() == HitResult.Type.BLOCK ? hit.getLocation() : from.add(c.getLookAngle().scale(range));
    }

    /** Throws something through the air; a player takes no fall damage from the throw itself. */
    private static void push(LivingEntity t, Vec3 motion) {
        if (t.getBbHeight() > 4.0F) return;
        t.setDeltaMovement(motion);
        t.hurtMarked = true;
        if (t instanceof Player) t.fallDistance = 0;
    }

    private static void line(ServerLevel sl, Vec3 from, Vec3 to, ParticleOptions type, int perBlock, double spread) {
        Vec3 step = to.subtract(from);
        int n = Math.min(400, (int) (step.length() * perBlock) + 1);
        for (int i = 0; i <= n; i++) {
            Vec3 p = from.add(step.scale((double) i / n));
            sl.sendParticles(type, p.x, p.y, p.z, 1, spread, spread, spread, 0);
        }
    }

    private static void sound(ServerLevel sl, Vec3 at, HeroDef.Elem e) {
        sl.playSound(null, at.x, at.y, at.z, e.sound, SoundSource.PLAYERS, 0.8F, 1.0F);
    }

    // ---------------------------------------------------------------- time

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.level instanceof ServerLevel sl)) return;
        TempBlocks.get(sl).tick(sl);
        if (PENDING.isEmpty()) return;
        long now = sl.getGameTime();
        List<Pending> due = new ArrayList<>();
        PENDING.removeIf(p -> {
            if (p.dim() != sl.dimension() || p.at() > now) return false;
            due.add(p);
            return true;
        });
        for (Pending p : due) {
            if (!(sl.getEntity(p.caster()) instanceof LivingEntity c) || !c.isAlive()) continue;
            Ctx x = new Ctx();
            x.sl = sl;
            x.c = c;
            x.spell = p.spell();
            x.level = p.level();
            x.power = p.power();
            x.e = p.e();
            run(x, p.def(), p.from());
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || FLY.isEmpty()) return;
        Long end = FLY.get(p.getUUID());
        if (end != null && p.level().getGameTime() >= end) stopFlying(p);
    }

    private static void stopFlying(ServerPlayer p) {
        FLY.remove(p.getUUID());
        if (p.getAbilities().instabuild || p.isSpectator()) return;
        p.getAbilities().mayfly = false;
        p.getAbilities().flying = false;
        p.onUpdateAbilities();
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && FLY.containsKey(p.getUUID())) stopFlying(p);
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent e) {
        if (e.getLevel() instanceof ServerLevel sl && TempBlocks.get(sl).take(e.getPos())) {
            e.setCanceled(true);
            sl.removeBlock(e.getPos(), false);
        }
    }

    @SubscribeEvent
    public static void onStop(ServerStoppedEvent e) {
        PENDING.clear();
        FLY.clear();
    }
}
