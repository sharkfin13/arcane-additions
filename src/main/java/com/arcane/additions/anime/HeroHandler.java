package com.arcane.additions.anime;

import com.arcane.additions.mobs.AddonEntities;
import com.arcane.additions.spells.HeroSpell;
import io.redspace.ironsspellbooks.damage.DamageSources;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import org.joml.Vector3f;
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
import java.util.HashSet;
import java.util.Set;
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

    static class Ctx {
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

    /** Something that runs once every tick until it says it is done (a held ball, a flying ball, a burn, an aura). */
    interface Task {
        boolean tick(ServerLevel sl);
    }

    private record Anim(ResourceKey<Level> dim, Task task) {}

    private static final List<Anim> ANIMS = new ArrayList<>();

    static void add(ServerLevel sl, Task task) {
        ANIMS.add(new Anim(sl.dimension(), task));
    }

    private static final List<Pending> PENDING = new ArrayList<>();
    private static final Map<UUID, Long> FLY = new HashMap<>();

    /** Why the spell cannot be cast now (the end of a lang key), or null. */
    public static String refusal(HeroDef d, ServerPlayer p) {
        for (Op o : ops(d)) {
            if ((o.name().equals("target") || o.name().equals("renge")) && aimed(p, o.d(0, 16)) == null) return "no_target";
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
            case "morph" -> Morph.start(c, o.s(0), (int) secs(x, o.d(1, 15)), x.hit.isEmpty() ? null : x.hit.get(0));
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
            case "hand" -> {
                int n = (int) o.d(0, 10);
                String shape = o.s(1).isEmpty() ? "orb" : o.s(1);
                double size = o.d(2, 0.35);
                int[] age = {0};
                LivingEntity cc = c;
                ParticleOptions p = pt;
                FxModel fx = new FxModel();
                Ctx cx0 = x;
                ANIMS.add(new Anim(sl.dimension(), s2 -> {
                    if (!cc.isAlive() || age[0] >= n) return true;
                    if (FxModel.has(shape)) { fx.draw(s2, shape, handPos(cc), size, cc.getLookAngle(), cx0.e, null); age[0]++; }
                    else shape(s2, shape, handPos(cc), size, age[0]++, cc.getLookAngle(), p, cc);
                    return false;
                }));
            }
            case "ball" -> {
                double speed = o.d(0, 1.0), hitR = o.d(1, 0.4), range = o.d(2, 20), mult = o.d(3, 2.0), boom = o.d(4, 3.0), size = o.d(6, 0.4);
                String shape = o.s(5).isEmpty() ? "orb" : o.s(5);
                int ign = (int) o.d(7, 0);
                int slowSecs = (int) o.d(8, 0);
                String then = o.s(9);
                Vec3 dir = look;
                Vec3[] pos = {handPos(c)};
                double[] travelled = {0};
                int[] age = {0};
                Ctx cx = x;
                HeroDef.Elem el = x.e;
                ParticleOptions p = pt;
                sound(sl, pos[0], el);
                FxModel fx = new FxModel();
                ANIMS.add(new Anim(sl.dimension(), s2 -> {
                    if (!cx.c.isAlive()) return true;
                    Vec3 next = pos[0].add(dir.scale(speed));
                    BlockHitResult bh = s2.clip(new ClipContext(pos[0], next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, cx.c));
                    boolean blocked = bh.getType() == HitResult.Type.BLOCK;
                    if (blocked) next = bh.getLocation();
                    if (FxModel.has(shape)) { fx.draw(s2, shape, next, size, dir, el, null); age[0]++; }
                    else shape(s2, shape, next, size, age[0]++, dir, p, cx.c);
                    travelled[0] += speed;
                    if (blocked || !enemies(s2, cx.c, next, hitR + 0.6).isEmpty() || travelled[0] >= range) {
                        explode(cx, s2, next, boom, mult, p, el, ign, slowSecs);
                        if (then.isEmpty() && (shape.equals("rasen") || shape.equals("vanish"))) HeroArts.impact(cx, s2, next, Math.max(0.6, size * 2));
                        HeroArts.after(cx, s2, next, then, boom, mult);
                        return true;
                    }
                    pos[0] = next;
                    return false;
                }));
            }
            case "dashhit" -> {
                double dist = o.d(0, 6), mult = o.d(1, 2.0), kbv = o.d(2, 0.8);
                String shape = o.s(3).isEmpty() ? "arc" : o.s(3);
                double shapeSize = o.d(4, 0.5);
                Vec3 dir = new Vec3(look.x, 0, look.z).normalize();
                double speed = 1.2;
                int steps = (int) Math.ceil(dist / speed);
                int[] age = {0};
                Set<UUID> done = new HashSet<>();
                Ctx cx = x;
                ParticleOptions p = pt;
                FxModel fx = new FxModel();
                boolean ball = shape.equals("rasen") || shape.equals("wakusei") || shape.equals("vanish");
                double burst = Math.max(0.6, Math.min(2.2, shapeSize * 2.2));
                if (ball && look.y < -0.45) { // aimed at the ground: slam it straight down
                    BlockHitResult floor = sl.clip(new ClipContext(c.getEyePosition(), c.getEyePosition().add(look.scale(5)),
                            ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, c));
                    if (floor.getType() == HitResult.Type.BLOCK) {
                        Vec3 at = floor.getLocation().add(0, 0.3, 0);
                        HeroArts.impact(cx, sl, at, burst);
                        for (LivingEntity t : enemies(sl, c, at, 1.6 + burst)) {
                            damage(cx, t, mult);
                            HeroArts.spin(sl, t);
                            push(t, t.position().subtract(at).multiply(1, 0, 1).normalize().scale(kbv).add(0, 0.45, 0));
                        }
                        break;
                    }
                }
                ANIMS.add(new Anim(sl.dimension(), s2 -> {
                    LivingEntity cc = cx.c;
                    if (!cc.isAlive()) return true;
                    Vec3 hand = handPos(cc);
                    boolean wall = ball && s2.clip(new ClipContext(hand, hand.add(dir.scale(speed)), ClipContext.Block.COLLIDER,
                            ClipContext.Fluid.NONE, cc)).getType() == HitResult.Type.BLOCK;
                    if (age[0] >= steps || wall) { // nobody was hit: the ball still bursts where the run ends
                        if (ball && done.isEmpty()) HeroArts.impact(cx, s2, hand, burst);
                        return true;
                    }
                    push(cc, new Vec3(dir.x * speed, 0.04, dir.z * speed));
                    cc.fallDistance = 0;
                    if (FxModel.has(shape)) { fx.draw(s2, shape, handPos(cc), shapeSize, dir, cx.e, null); age[0]++; }
                    else shape(s2, shape, handPos(cc), shapeSize, age[0]++, dir, p, cc);
                    for (LivingEntity t : enemies(s2, cc, cc.getBoundingBox().getCenter(), 1.8)) {
                        if (!done.add(t.getUUID())) continue;
                        if (ball && done.size() == 1) HeroArts.impact(cx, s2, t.getBoundingBox().getCenter(), burst);
                        damage(cx, t, mult);
                        if (shape.equals("rasen") || shape.equals("wakusei") || shape.equals("vanish")) HeroArts.spin(s2, t);
                        Vec3 away = t.position().subtract(cc.position()).multiply(1, 0, 1);
                        if (away.lengthSqr() < 0.01) away = dir;
                        push(t, away.normalize().scale(kbv).add(0, 0.25, 0));
                    }
                    return false;
                }));
            }
            case "burn" -> {
                int total = (int) secs(x, o.d(0, 10));
                double m = o.d(1, 0.5);
                boolean black = o.s(2).equals("black");
                Ctx cx = x;
                for (LivingEntity t : new ArrayList<>(x.hit)) {
                    int[] age = {0};
                    ParticleOptions p = black ? ParticleTypes.SOUL_FIRE_FLAME : pt;
                    ANIMS.add(new Anim(sl.dimension(), s2 -> {
                        if (!t.isAlive() || age[0] >= total) return true;
                        age[0]++;
                        t.clearFire();
                        s2.sendParticles(p, t.getX(), t.getY() + t.getBbHeight() * 0.5, t.getZ(), 4, t.getBbWidth() * 0.3, t.getBbHeight() * 0.35, t.getBbWidth() * 0.3, 0.02);
                        if (black) s2.sendParticles(ParticleTypes.SMOKE, t.getX(), t.getY() + t.getBbHeight() * 0.8, t.getZ(), 1, 0.2, 0.2, 0.2, 0.01);
                        if (age[0] % 10 == 0) damage(cx, t, m);
                        return false;
                    }));
                }
            }
            case "aura" -> {
                int n = (int) secs(x, o.d(0, 10));
                String shape = o.s(1).isEmpty() ? "chakra" : o.s(1);
                double size = o.d(2, 1.0);
                int[] age = {0};
                LivingEntity cc = c;
                ParticleOptions p = pt;
                FxModel fx = new FxModel();
                Ctx cx0 = x;
                ANIMS.add(new Anim(sl.dimension(), s2 -> {
                    if (!cc.isAlive() || age[0] >= n) return true;
                    if (FxModel.has(shape)) { fx.draw(s2, shape, cc.position(), size, cc.getLookAngle(), cx0.e, cc); age[0]++; }
                    else shape(s2, shape, cc.position(), size, age[0]++, cc.getLookAngle(), p, cc);
                    return false;
                }));
            }
            case "mark" -> {
                int n = (int) secs(x, o.d(0, 5));
                String shape = o.s(1).isEmpty() ? "ring" : o.s(1);
                double size = o.d(2, 0.6);
                for (LivingEntity t : new ArrayList<>(x.hit)) {
                    int[] age = {0};
                    ParticleOptions p = pt;
                    LivingEntity cc = c;
                    FxModel fx = new FxModel();
                    Ctx cx0 = x;
                    ANIMS.add(new Anim(sl.dimension(), s2 -> {
                        if (!t.isAlive() || age[0] >= n) return true;
                        if (FxModel.has(shape)) { fx.draw(s2, shape, t.position(), size, cc.getLookAngle().scale(-1), cx0.e, t); age[0]++; }
                        else shape(s2, shape, t.getEyePosition().add(0, 0.2, 0), size, age[0]++, cc.getLookAngle().scale(-1), p, cc);
                        return false;
                    }));
                }
            }
            case "shadow" -> HeroArts.shadow(x, o.d(0, 6), o.d(1, 0));
            case "renge" -> HeroArts.renge(x, o.d(0, 4), o.d(1, 4.0), o.d(2, 4.0));
            case "sfx" -> HeroArts.sfx(x, o.s(0), o.d(1, 1.0), o.d(2, 1.0));
            case "stay" -> HeroArts.stay(x, o.d(0, 3), o.s(1), o.d(2, 1.0));
            case "reach" -> HeroArts.line(x, o.d(0, 3), 0, o.s(1));
            case "kirin" -> HeroArts.kirin(x, o.d(0, 30), o.d(1, 9.0));
            case "chibaku" -> HeroArts.chibaku(x, o.d(0, 30), o.d(1, 4.0), o.d(2, 9.0));
            case "shock" -> {
                // a shock wave that travels forward and widens: range, damage, knock back, final radius
                double range = o.d(0, 10), mult = o.d(1, 2.0), kbv = o.d(2, 1.2), wide = o.d(3, 2.5);
                Vec3 dir = look;
                Vec3 from = handPos(c);
                double[] dist = {0};
                int[] age = {0};
                Set<UUID> done = new HashSet<>();
                Ctx cx = x;
                ParticleOptions p = pt;
                sound(sl, from, x.e);
                ANIMS.add(new Anim(sl.dimension(), s2 -> {
                    if (!cx.c.isAlive() || dist[0] >= range) return true;
                    dist[0] += 1.5;
                    double radius = 0.5 + wide * Math.min(1.0, dist[0] / range);
                    Vec3 at = from.add(dir.scale(dist[0]));
                    shape(s2, "ring", at, radius, age[0]++, dir, p, cx.c);
                    s2.sendParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 6, radius * 0.4, radius * 0.4, radius * 0.4, 0.05);
                    for (LivingEntity t : enemies(s2, cx.c, at, radius + 0.6)) {
                        if (!done.add(t.getUUID())) continue;
                        damage(cx, t, mult);
                        push(t, dir.scale(kbv).add(0, 0.25, 0));
                    }
                    return false;
                }));
            }
            case "wave" -> {
                // something running along the ground (ice, rock, flame): range, width, damage, height, hold seconds
                double range = o.d(0, 12), width = o.d(1, 3), mult = o.d(2, 2.0), height = o.d(3, 1.5);
                int hold = (int) o.d(4, 0);
                Vec3 flat = new Vec3(look.x, 0, look.z);
                Vec3 dir = flat.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : flat.normalize();
                Vec3 side = new Vec3(-dir.z, 0, dir.x);
                Vec3 from = c.position();
                double[] dist = {0};
                Set<UUID> done = new HashSet<>();
                Ctx cx = x;
                ParticleOptions p = pt;
                sound(sl, from, x.e);
                ANIMS.add(new Anim(sl.dimension(), s2 -> {
                    if (!cx.c.isAlive() || dist[0] >= range) return true;
                    dist[0] += 1.2;
                    Vec3 mid = from.add(dir.scale(dist[0]));
                    for (double w = -width / 2; w <= width / 2; w += 0.7) {
                        Vec3 b = mid.add(side.scale(w));
                        double top = height * (0.5 + s2.random.nextDouble() * 0.5);
                        line(s2, b, b.add(dir.scale(0.4)).add(0, top, 0), p, 4, 0.04);
                    }
                    for (LivingEntity t : enemies(s2, cx.c, mid.add(0, 1, 0), width / 2 + 1.0)) {
                        if (!done.add(t.getUUID())) continue;
                        damage(cx, t, mult);
                        push(t, dir.scale(0.4).add(0, 0.35, 0));
                        if (hold > 0) {
                            t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, hold * 20, 6), cx.c);
                            t.setTicksFrozen(t.getTicksRequiredToFreeze() + hold * 20);
                        }
                    }
                    return false;
                }));
            }
            case "tether" -> {
                // a visible line from the caster to everyone hit: seconds, colour
                int n = (int) secs(x, o.d(0, 2));
                Vector3f rgb = switch (o.s(1)) {
                    case "black" -> new Vector3f(0.05F, 0.02F, 0.08F);
                    case "green" -> new Vector3f(0.2F, 0.9F, 0.3F);
                    case "red" -> new Vector3f(0.85F, 0.1F, 0.1F);
                    case "pink" -> new Vector3f(1.0F, 0.45F, 0.65F);
                    case "brown" -> new Vector3f(0.45F, 0.28F, 0.12F);
                    case "purple" -> new Vector3f(0.5F, 0.15F, 0.7F);
                    default -> new Vector3f(0.9F, 0.9F, 0.85F);
                };
                DustParticleOptions dust = new DustParticleOptions(rgb, 1.2F);
                for (LivingEntity t : new ArrayList<>(x.hit)) {
                    int[] age = {0};
                    LivingEntity cc = c;
                    ANIMS.add(new Anim(sl.dimension(), s2 -> {
                        if (!t.isAlive() || !cc.isAlive() || age[0] >= n) return true;
                        if (age[0]++ % 2 == 0) line(s2, handPos(cc), t.getBoundingBox().getCenter(), dust, 4, 0.0);
                        return false;
                    }));
                }
            }
            default -> { }
        }
    }

    static void damage(Ctx x, LivingEntity t, double mult) {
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

    static List<LivingEntity> enemies(ServerLevel sl, LivingEntity c, Vec3 at, double radius) {
        return sl.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(radius),
                o -> o.isAlive() && !AnimeHandler.friendly(c, o) && o.getBoundingBox().getCenter().distanceTo(at) <= radius + 1);
    }

    private static List<LivingEntity> allies(ServerLevel sl, LivingEntity c, double radius) {
        return sl.getEntitiesOfClass(LivingEntity.class, c.getBoundingBox().inflate(radius), o -> o.isAlive() && AnimeHandler.friendly(c, o));
    }

    static LivingEntity aimed(LivingEntity c, double range) {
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
    static void push(LivingEntity t, Vec3 motion) {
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

    // ---------------------------------------------------------------- shapes and effects of the longer spells

    private static Vec3 handPos(LivingEntity c) {
        Vec3 f = c.getLookAngle();
        Vec3 right = new Vec3(-f.z, 0, f.x).normalize();
        return c.getEyePosition().add(f.scale(0.9)).add(right.scale(0.35)).add(0, -0.4, 0);
    }

    private static void explode(Ctx cx, ServerLevel sl, Vec3 at, double radius, double mult, ParticleOptions p, HeroDef.Elem el, int ign, int slowSecs) {
        sl.sendParticles(p, at.x, at.y, at.z, (int) (40 + radius * 25), radius * 0.4, radius * 0.4, radius * 0.4, 0.08);
        sl.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        for (int k = 0; k < 28; k++) {
            double a = Math.PI * 2 * k / 28;
            sl.sendParticles(p, at.x + Math.cos(a) * radius, at.y + 0.2, at.z + Math.sin(a) * radius, 1, 0.05, 0.05, 0.05, 0.02);
        }
        sound(sl, at, el);
        for (LivingEntity t : enemies(sl, cx.c, at, radius)) {
            damage(cx, t, mult);
            Vec3 away = t.getBoundingBox().getCenter().subtract(at).multiply(1, 0, 1);
            if (away.lengthSqr() < 0.01) away = cx.c.getLookAngle().multiply(1, 0, 1);
            push(t, away.normalize().scale(0.9).add(0, 0.3, 0));
            if (ign > 0) t.setSecondsOnFire(ign);
            if (slowSecs > 0) t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, slowSecs * 20, 2), cx.c);
        }
    }

    /** Draws one frame of a named shape (particles only; nothing in the world changes). */
    private static void shape(ServerLevel sl, String name, Vec3 c, double size, int age, Vec3 dir, ParticleOptions pt, LivingEntity owner) {
        Vec3 d = dir.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : dir.normalize();
        Vec3 u = d.cross(new Vec3(0, 1, 0));
        if (u.lengthSqr() < 1e-4) u = new Vec3(1, 0, 0);
        u = u.normalize();
        Vec3 v = d.cross(u).normalize();
        switch (name) {
            case "spiral", "rasen" -> {
                for (int arm = 0; arm < 2; arm++) {
                    for (int k = 0; k < 10; k++) {
                        double t = k / 10.0;
                        double ang = age * 0.9 + t * 5.0 + arm * Math.PI;
                        double r = size * (0.35 + 0.65 * Math.sin(t * Math.PI));
                        Vec3 p = c.add(d.scale((t - 0.5) * size * 1.6)).add(u.scale(Math.cos(ang) * r)).add(v.scale(Math.sin(ang) * r));
                        sl.sendParticles(pt, p.x, p.y, p.z, 1, 0, 0, 0, 0);
                    }
                }
                sl.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 2, size * 0.15, size * 0.15, size * 0.15, 0.01);
            }
            case "sphere" -> {
                for (int k = 0; k < 18; k++) {
                    double y = 1 - 2.0 * (k + 0.5) / 18, rr = Math.sqrt(1 - y * y), ang = k * 2.399963 + age * 0.35;
                    Vec3 p = c.add(u.scale(Math.cos(ang) * rr * size)).add(v.scale(y * size)).add(d.scale(Math.sin(ang) * rr * size));
                    sl.sendParticles(pt, p.x, p.y, p.z, 1, 0.02, 0.02, 0.02, 0);
                }
                sl.sendParticles(ParticleTypes.FLAME.equals(pt) ? ParticleTypes.LAVA : pt, c.x, c.y, c.z, 3, size * 0.2, size * 0.2, size * 0.2, 0.01);
            }
            case "shuriken", "windshuriken", "bijuushuriken", "metalshuriken", "papershuriken", "boomerang", "puppetblades", "weaponrain" -> {
                for (int arm = 0; arm < 4; arm++) {
                    double ang = age * 0.6 + arm * Math.PI / 2;
                    for (int k = 1; k <= 8; k++) {
                        double r = size * k / 8.0, bend = ang + k * 0.12;
                        Vec3 p = c.add(u.scale(Math.cos(bend) * r)).add(v.scale(Math.sin(bend) * r));
                        sl.sendParticles(pt, p.x, p.y, p.z, 1, 0, 0, 0, 0);
                    }
                }
                sl.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 2, 0.05, 0.05, 0.05, 0.01);
            }
            case "ring" -> {
                for (int k = 0; k < 20; k++) {
                    double ang = Math.PI * 2 * k / 20 + age * 0.3;
                    Vec3 p = c.add(u.scale(Math.cos(ang) * size)).add(v.scale(Math.sin(ang) * size));
                    sl.sendParticles(pt, p.x, p.y, p.z, 1, 0, 0, 0, 0);
                }
            }
            case "sharingan" -> {
                DustParticleOptions red = new DustParticleOptions(new Vector3f(0.85F, 0.05F, 0.05F), 1.1F);
                for (int k = 0; k < 18; k++) {
                    double ang = Math.PI * 2 * k / 18;
                    Vec3 p = c.add(u.scale(Math.cos(ang) * size)).add(v.scale(Math.sin(ang) * size));
                    sl.sendParticles(red, p.x, p.y, p.z, 1, 0, 0, 0, 0);
                }
                for (int k = 0; k < 3; k++) {
                    double ang = age * 0.25 + k * Math.PI * 2 / 3;
                    Vec3 p = c.add(u.scale(Math.cos(ang) * size * 0.55)).add(v.scale(Math.sin(ang) * size * 0.55));
                    sl.sendParticles(ParticleTypes.CRIT, p.x, p.y, p.z, 2, 0.02, 0.02, 0.02, 0);
                    sl.sendParticles(red, p.x, p.y, p.z, 2, 0.04, 0.04, 0.04, 0);
                }
            }
            case "arc" -> {
                RandomSourceHolder.arc(sl, c, size);
            }
            case "chakra" -> {
                for (int k = 0; k < 6; k++) {
                    double ang = sl.random.nextDouble() * Math.PI * 2;
                    sl.sendParticles(pt, c.x + Math.cos(ang) * 0.6 * size, c.y + sl.random.nextDouble() * 2.0 * size, c.z + Math.sin(ang) * 0.6 * size, 1, 0.05, 0.1, 0.05, 0.02);
                }
            }
            case "ofa" -> {
                // green lightning running over the body
                DustParticleOptions green = new DustParticleOptions(new Vector3f(0.25F, 1.0F, 0.45F), 0.8F);
                for (int k = 0; k < 4; k++) {
                    Vec3 a = c.add((sl.random.nextDouble() - 0.5) * size, sl.random.nextDouble() * 1.8 * size, (sl.random.nextDouble() - 0.5) * size);
                    Vec3 b = a.add((sl.random.nextDouble() - 0.5) * 0.7, (sl.random.nextDouble() - 0.5) * 0.7, (sl.random.nextDouble() - 0.5) * 0.7);
                    line(sl, a, b, green, 8, 0.0);
                }
            }
            case "wings" -> {
                if (age % 3 != 0) return;
                DustParticleOptions red = new DustParticleOptions(new Vector3f(0.8F, 0.08F, 0.1F), 1.2F);
                Vec3 f = Vec3.directionFromRotation(0, owner.getYRot());
                Vec3 r = new Vec3(-f.z, 0, f.x);
                for (int sd = -1; sd <= 1; sd += 2) {
                    for (int k = 1; k <= 9; k++) {
                        Vec3 p = c.add(r.scale(sd * (0.2 + k * 0.2 * size))).add(f.scale(-0.35)).add(0, 1.3 + Math.sin(k * 0.35) * 0.7 * size, 0);
                        line(sl, p, p.add(0, -0.25 - k * 0.05 * size, 0), red, 8, 0.0);
                    }
                }
            }
            case "spikes" -> {
                for (int k = 0; k < 8; k++) {
                    double ang = Math.PI * 2 * k / 8;
                    Vec3 b = c.add(Math.cos(ang) * size, -1.2, Math.sin(ang) * size);
                    line(sl, b, b.add(-Math.cos(ang) * size * 0.4, 0.6 + (k % 3) * 0.4, -Math.sin(ang) * size * 0.4), pt, 4, 0.02);
                }
            }
            case "gate" -> {
                for (int k = 0; k < 4; k++) {
                    double ang = sl.random.nextDouble() * Math.PI * 2;
                    sl.sendParticles(ParticleTypes.CLOUD, c.x + Math.cos(ang) * 0.5, c.y + sl.random.nextDouble() * 1.8, c.z + Math.sin(ang) * 0.5, 1, 0.05, 0.2, 0.05, 0.03);
                }
                DustParticleOptions glow = new DustParticleOptions(new Vector3f(0.9F, 0.15F, 0.1F), 1.0F);
                sl.sendParticles(glow, c.x, c.y + 1.0, c.z, 5, 0.4, 0.8, 0.4, 0);
            }
            case "human_rib", "human_skel", "human_full" -> humanoid(sl, name, c, size, age, owner, pt);
            default -> sl.sendParticles(pt, c.x, c.y, c.z, 6, size * 0.3, size * 0.3, size * 0.3, 0.01);
        }
    }

    /** A giant figure around the caster, drawn with lines of particles (rib cage, skeleton or armoured warrior). */
    private static void humanoid(ServerLevel sl, String kind, Vec3 base, double S, int age, LivingEntity owner, ParticleOptions pt) {
        if (age % 2 != 0) return;
        Vec3 f = Vec3.directionFromRotation(0, owner.getYRot());
        Vec3 r = new Vec3(-f.z, 0, f.x);
        java.util.function.Function<double[], Vec3> w = q -> base.add(r.scale(q[0] * S)).add(0, q[1] * S, 0).add(f.scale(q[2] * S));
        ParticleOptions p = pt;
        // spine and ribs
        line(sl, w.apply(new double[]{0, 0.95, 0}), w.apply(new double[]{0, 1.55, 0}), p, 3, 0.02);
        for (double y = 1.1; y <= 1.5; y += 0.1) {
            line(sl, w.apply(new double[]{-0.33, y, 0.1}), w.apply(new double[]{0, y + 0.05, 0.2}), p, 3, 0.02);
            line(sl, w.apply(new double[]{0.33, y, 0.1}), w.apply(new double[]{0, y + 0.05, 0.2}), p, 3, 0.02);
        }
        if (kind.equals("human_rib")) return;
        // shoulders, arms, head
        line(sl, w.apply(new double[]{-0.42, 1.52, 0}), w.apply(new double[]{0.42, 1.52, 0}), p, 3, 0.02);
        for (int side = -1; side <= 1; side += 2) {
            line(sl, w.apply(new double[]{side * 0.42, 1.52, 0}), w.apply(new double[]{side * 0.55, 1.1, 0.3}), p, 3, 0.02);
            line(sl, w.apply(new double[]{side * 0.55, 1.1, 0.3}), w.apply(new double[]{side * 0.45, 0.85, 0.75}), p, 3, 0.02);
            line(sl, w.apply(new double[]{side * 0.2, 0.95, 0}), w.apply(new double[]{side * 0.2, 0.5, 0.05}), p, 3, 0.02);
            line(sl, w.apply(new double[]{side * 0.2, 0.5, 0.05}), w.apply(new double[]{side * 0.25, 0, 0}), p, 3, 0.02);
        }
        for (int k = 0; k < 12; k++) {
            double ang = Math.PI * 2 * k / 12;
            Vec3 q = w.apply(new double[]{Math.cos(ang) * 0.2, 1.78 + Math.sin(ang) * 0.2, 0});
            sl.sendParticles(p, q.x, q.y, q.z, 1, 0.01, 0.01, 0.01, 0);
        }
        if (kind.equals("human_skel")) return;
        // armour: helmet crest, shoulder plates and a long blade
        line(sl, w.apply(new double[]{0, 1.98, 0}), w.apply(new double[]{0, 2.2, -0.25}), p, 3, 0.02);
        for (int side = -1; side <= 1; side += 2) {
            line(sl, w.apply(new double[]{side * 0.42, 1.62, 0}), w.apply(new double[]{side * 0.62, 1.55, 0}), p, 3, 0.02);
            line(sl, w.apply(new double[]{side * 0.62, 1.55, 0}), w.apply(new double[]{side * 0.58, 1.3, 0}), p, 3, 0.02);
        }
        line(sl, w.apply(new double[]{0.45, 0.85, 0.75}), w.apply(new double[]{0.45, 1.9, 1.5}), ParticleTypes.END_ROD, 3, 0.01);
    }

    /** Lightning around a point (the sound of a thousand birds). */
    private static final class RandomSourceHolder {
        static void arc(ServerLevel sl, Vec3 c, double size) {
            for (int a = 0; a < 5; a++) {
                Vec3 prev = c;
                for (int k = 0; k < 4; k++) {
                    Vec3 nxt = prev.add((sl.random.nextDouble() - 0.5) * size, (sl.random.nextDouble() - 0.5) * size, (sl.random.nextDouble() - 0.5) * size);
                    sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, nxt.x, nxt.y, nxt.z, 1, 0.01, 0.01, 0.01, 0);
                    prev = nxt;
                }
            }
        }
    }

    // ---------------------------------------------------------------- time

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.level instanceof ServerLevel sl)) return;
        TempBlocks.get(sl).tick(sl);
        if (!ANIMS.isEmpty()) {
            for (Anim an : new ArrayList<>(ANIMS)) {
                if (an.dim() != sl.dimension()) continue;
                boolean done;
                try {
                    done = an.task().tick(sl);
                } catch (RuntimeException ex) {
                    done = true;
                }
                if (done) ANIMS.remove(an);
            }
        }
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
        ANIMS.clear();
        FLY.clear();
    }
}
