package com.arcane.additions.anime;

import com.arcane.additions.ArcaneAdditions;
import com.arcane.additions.mobs.AddonEntities;
import com.arcane.additions.spells.AnimeSpell;
import io.redspace.ironsspellbooks.api.entity.IMagicEntity;
import io.redspace.ironsspellbooks.api.events.SpellPreCastEvent;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.damage.DamageSources;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import org.joml.Vector3f;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** What the anime style spells do. Everything here runs on the server; nothing lasts past a server stop but the ice. */
@Mod.EventBusSubscriber(modid = ArcaneAdditions.MODID)
public class AnimeHandler {
    private static final String NOFALL = "aa_anime_nofall";
    private static final String PHASE = "aa_anime_phase";
    private static final String FLAME = "aa_anime_flame";

    private record Spot(ResourceKey<Level> dim, Vec3 pos, float health, long time) {}
    private record Erase(UUID target, ResourceKey<Level> dim, long end) {}
    private record Decay(UUID caster, ResourceKey<Level> dim, Vec3 center, long start, int radius, float damage, AnimeSpell spell) {}
    private static class Gates {
        ResourceKey<Level> dim;
        Vec3 a, b;
        long end;
    }

    private static class Sword {
        final AnimeSpell spell;
        final ResourceKey<Level> dim;
        final long end;
        final float damage;
        final ParticleOptions trail;
        long next;

        Sword(AnimeSpell spell, ResourceKey<Level> dim, long end, float damage, ParticleOptions trail) {
            this.trail = trail;
            this.spell = spell;
            this.dim = dim;
            this.end = end;
            this.damage = damage;
        }
    }

    private static final ParticleOptions BLOOD = new DustParticleOptions(new Vector3f(0.75F, 0.03F, 0.06F), 1.3F);
    private static final Map<UUID, Long> ARMOR = new HashMap<>();
    private static final Map<UUID, Sword> SWORDS = new HashMap<>();
    private static final Map<UUID, ArrayDeque<Spot>> HISTORY = new HashMap<>();
    private static final Map<UUID, Erase> ERASING = new HashMap<>();
    private static final Map<UUID, Gates> GATES = new HashMap<>();
    private static final Map<UUID, UUID> FLOATING = new HashMap<>();
    private static final Map<UUID, Long> GATE_WAIT = new HashMap<>();
    private static final List<Decay> DECAYS = new ArrayList<>();

    // ---------------------------------------------------------------- casting

    /** Why the spell cannot be cast now (the end of a lang key), or null. */
    public static String refusal(AnimeSpell.Kind kind, ServerPlayer p, int level) {
        return switch (kind) {
            case ERASURE -> aimed(p, 24) == null ? "no_target" : null;
            case ZERO_GRAVITY -> floating(p) == null && aimed(p, 20) == null ? "no_target" : null;
            case BLACK_WHIP -> aimed(p, 24) == null && block(p, 24) == null ? "too_far" : null;
            case WARP_GATE, DECAY -> block(p, kind == AnimeSpell.Kind.DECAY ? 10 : 32) == null ? "too_far" : null;
            case PERMEATION -> through(p, level) == null ? "no_wall" : null;
            case REWIND -> HISTORY.containsKey(rewindTarget(p).getUUID()) ? null : "no_history";
            case RAILGUN -> p.getAbilities().instabuild || p.getInventory().contains(new ItemStack(Items.GOLD_NUGGET)) ? null : "no_coin";
            case SPARK_SPEAR -> aimed(p, 24) == null ? "no_target" : null;
            case THUNDERFALL -> aimed(p, 32) == null && block(p, 32) == null ? "too_far" : null;
            case CURSE_BLOOD -> aimed(p, 24) == null ? "no_target" : null;
            default -> null;
        };
    }

    public static void cast(AnimeSpell spell, AnimeSpell.Kind kind, LivingEntity c, int level, float power) {
        if (!(c.level() instanceof ServerLevel sl)) return;
        long now = sl.getGameTime();
        switch (kind) {
            case BLAST -> blast(spell, sl, c, power);
            case HALF_HOT_COLD -> halfHotCold(spell, sl, c, level, power);
            case BLACK_WHIP -> whip(spell, sl, c, power);
            case ZERO_GRAVITY -> zeroGravity(sl, c, level);
            case ERASURE -> {
                LivingEntity t = aimed(c, 24);
                if (t == null) return;
                ERASING.put(c.getUUID(), new Erase(t.getUUID(), sl.dimension(), now + (5 + level) * 20L));
                sound(sl, c.position(), SoundEvents.ENDER_EYE_DEATH, 0.6F);
            }
            case DECAY -> {
                BlockHitResult hit = block(c, 10);
                if (hit == null) return;
                DECAYS.add(new Decay(c.getUUID(), sl.dimension(), Vec3.atBottomCenterOf(hit.getBlockPos().above()),
                        now, 3 + level, power, spell));
                sound(sl, hit.getLocation(), SoundEvents.WITHER_BREAK_BLOCK, 0.5F);
            }
            case WARP_GATE -> gate(sl, c, level);
            case PERMEATION -> {
                Vec3 to = through(c, level);
                if (to == null) return;
                puff(sl, c.position().add(0, 1, 0), ParticleTypes.END_ROD, 20);
                c.teleportTo(to.x, to.y, to.z);
                c.getPersistentData().putLong(PHASE, now + 40);
                puff(sl, to.add(0, 1, 0), ParticleTypes.END_ROD, 20);
                sound(sl, to, SoundEvents.ENDERMAN_TELEPORT, 1.6F);
            }
            case REWIND -> rewind(sl, c, level);
            case RAILGUN -> railgun(spell, sl, c, power);
            case SPARK_SPEAR -> sparkSpear(spell, sl, c, power);
            case THUNDERFALL -> thunderfall(spell, sl, c, power);
            case IRON_SAND -> {
                SWORDS.put(c.getUUID(), new Sword(spell, sl.dimension(), now + (10 + 2 * level) * 20L, power, ParticleTypes.SMOKE));
                puff(sl, c.position().add(0, 1, 0), ParticleTypes.SMOKE, 50);
                sound(sl, c.position(), SoundEvents.ARMOR_EQUIP_IRON, 0.6F);
            }
            case EM_RADAR -> {
                for (LivingEntity t : sl.getEntitiesOfClass(LivingEntity.class, c.getBoundingBox().inflate(16 + 8 * level),
                        o -> o != c && o.isAlive())) {
                    t.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100 + 20 * level, 0, false, false), c);
                }
                puff(sl, c.position().add(0, 1, 0), ParticleTypes.ELECTRIC_SPARK, 40);
                sound(sl, c.position(), SoundEvents.BEACON_POWER_SELECT, 1.8F);
            }
            case BLOOD_MOLD -> {
                SWORDS.put(c.getUUID(), new Sword(spell, sl.dimension(), now + (10 + 5 * (level - 1)) * 20L, power, BLOOD));
                puff(sl, c.position().add(0, 1, 0), BLOOD, 50);
                sound(sl, c.position(), SoundEvents.HONEY_BLOCK_SLIDE, 0.6F);
            }
            case BLOOD_FIST -> {
                Vec3 look = c.getLookAngle();
                Vec3 at = c.getEyePosition().add(look.scale(2));
                puff(sl, at, BLOOD, 40);
                sound(sl, at, SoundEvents.PLAYER_ATTACK_STRONG, 0.7F);
                for (LivingEntity t : enemies(sl, c, at, 2.2)) {
                    if (!DamageSources.applyDamage(t, power, spell.getDamageSource(c))) continue;
                    if (t.getBbHeight() < 4.0F) push(t, look.scale(1.1).add(0, 0.3, 0));
                }
            }
            case BLOOD_ARMOR -> {
                int ticks = (15 + 5 * level) * 20;
                c.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, ticks, 4));
                c.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, ticks, 1));
                if (c instanceof ServerPlayer) ARMOR.put(c.getUUID(), now + ticks);
                puff(sl, c.position().add(0, 1, 0), BLOOD, 60);
                sound(sl, c.position(), SoundEvents.ARMOR_EQUIP_NETHERITE, 0.8F);
            }
            case BLOOD_LANCE -> {
                Vec3 from = c.getEyePosition().add(0, -0.2, 0);
                HitResult wall = sl.clip(new ClipContext(from, from.add(c.getLookAngle().scale(16)),
                        ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, c));
                Vec3 to = wall.getLocation();
                line(sl, from, to, BLOOD, 6, 0.12);
                puff(sl, to, ParticleTypes.CRIT, 20);
                sound(sl, to, SoundEvents.TRIDENT_HIT, 0.7F);
                for (LivingEntity t : sl.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(2),
                        o -> o.isAlive() && !friendly(c, o))) {
                    AABB box = t.getBoundingBox().inflate(0.6);
                    if (box.contains(from) || box.clip(from, to).isPresent()) {
                        DamageSources.applyDamage(t, power, spell.getDamageSource(c));
                    }
                }
            }
            case FLOWER_SHIELD -> {
                int ticks = (5 + level) * 20;
                c.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, ticks, 2));
                c.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, ticks, 2));
                for (int i = 0; i < 24; i++) {
                    double a = Math.PI * 2 * i / 24;
                    sl.sendParticles(ParticleTypes.CHERRY_LEAVES, c.getX() + Math.cos(a) * 1.4, c.getY() + 1.0,
                            c.getZ() + Math.sin(a) * 1.4, 2, 0.1, 0.4, 0.1, 0.01);
                }
                for (LivingEntity t : enemies(sl, c, c.position(), 3.0)) {
                    if (t.getBbHeight() < 4.0F) push(t, t.position().subtract(c.position()).multiply(1, 0, 1).normalize().scale(0.8).add(0, 0.2, 0));
                }
                sound(sl, c.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1.2F);
            }
            case CURSE_BLOOD -> {
                LivingEntity t = aimed(c, 24);
                if (t == null) return;
                Vec3 to = t.getBoundingBox().getCenter();
                line(sl, c.getEyePosition().add(0, -0.3, 0), to, BLOOD, 5, 0.05);
                puff(sl, to, ParticleTypes.SOUL, 25);
                if (DamageSources.applyDamage(t, power, spell.getDamageSource(c))) {
                    t.removeEffect(MobEffects.REGENERATION);
                    t.addEffect(new MobEffectInstance(MobEffects.WITHER, (6 + 2 * level) * 20, 1), c);
                    t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, (6 + 2 * level) * 20, 0), c);
                }
                sound(sl, to, SoundEvents.SOUL_ESCAPE, 0.8F);
            }
            case HATE_LIGHT -> {
                int ticks = (20 + 5 * level) * 20;
                c.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, ticks, 0));
                c.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, ticks, 0));
                c.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, ticks, 0));
                c.addEffect(new MobEffectInstance(MobEffects.JUMP, ticks, 0));
                puff(sl, c.position().add(0, 1, 0), BLOOD, 60);
                sound(sl, c.position(), SoundEvents.WARDEN_HEARTBEAT, 0.8F);
            }
            case BLOOD_SLASH -> {
                int n = 3 + level;
                Vec3 eye = c.getEyePosition().add(0, -0.3, 0);
                Set<LivingEntity> done = new HashSet<>();
                for (int i = 0; i < n; i++) {
                    Vec3 dir = c.getLookAngle().yRot((float) Math.toRadians((i - (n - 1) / 2.0) * 12));
                    HitResult wall = sl.clip(new ClipContext(eye, eye.add(dir.scale(14)),
                            ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, c));
                    Vec3 to = wall.getLocation();
                    line(sl, eye, to, BLOOD, 3, 0.04);
                    for (LivingEntity t : sl.getEntitiesOfClass(LivingEntity.class, new AABB(eye, to).inflate(2),
                            o -> o.isAlive() && !friendly(c, o))) {
                        AABB box = t.getBoundingBox().inflate(0.4);
                        if (done.contains(t) || !(box.contains(eye) || box.clip(eye, to).isPresent())) continue;
                        done.add(t);
                        DamageSources.applyDamage(t, power, spell.getDamageSource(c));
                    }
                }
                sound(sl, c.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 0.6F);
            }
            case DOUBLE -> {
                for (DoubleEntity old : sl.getEntitiesOfClass(DoubleEntity.class, c.getBoundingBox().inflate(128))) {
                    if (c.getUUID().equals(old.ownerId())) old.discard();
                }
                DoubleEntity d = AddonEntities.DOUBLE.get().create(sl);
                if (d == null) return;
                Vec3 side = c.getLookAngle().yRot((float) Math.PI / 2F).multiply(1.2, 0, 1.2);
                d.moveTo(c.getX() + side.x, c.getY(), c.getZ() + side.z, c.getYRot(), 0F);
                if (!sl.noCollision(d)) d.moveTo(c.getX(), c.getY(), c.getZ(), c.getYRot(), 0F);
                d.setup(c, (15 + 5 * level) * 20, power);
                sl.addFreshEntity(d);
                puff(sl, d.position().add(0, 1, 0), ParticleTypes.POOF, 30);
                sound(sl, d.position(), SoundEvents.ILLUSIONER_MIRROR_MOVE, 1.0F);
            }
        }
    }

    // ---------------------------------------------------------------- the spells

    /** A coin shot along a straight line; hits every enemy on the way. Blocks are not broken. */
    private static void railgun(AnimeSpell spell, ServerLevel sl, LivingEntity c, float power) {
        if (c instanceof Player p && !p.getAbilities().instabuild) {
            for (ItemStack s : p.getInventory().items) {
                if (s.is(Items.GOLD_NUGGET)) {
                    s.shrink(1);
                    break;
                }
            }
        }
        Vec3 from = c.getEyePosition().add(0, -0.2, 0);
        HitResult wall = sl.clip(new ClipContext(from, from.add(c.getLookAngle().scale(48)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, c));
        Vec3 to = wall.getLocation();
        line(sl, from, to, ParticleTypes.ELECTRIC_SPARK, 4, 0.12);
        line(sl, from, to, ParticleTypes.END_ROD, 3, 0.02);
        sl.sendParticles(ParticleTypes.EXPLOSION, to.x, to.y, to.z, 4, 0.5, 0.5, 0.5, 0);
        sound(sl, c.position(), SoundEvents.LIGHTNING_BOLT_THUNDER, 1.8F);
        sound(sl, to, SoundEvents.GENERIC_EXPLODE, 1.4F);
        for (LivingEntity t : sl.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(2),
                o -> o.isAlive() && !friendly(c, o))) {
            AABB box = t.getBoundingBox().inflate(0.8);
            if (box.contains(from) || box.clip(from, to).isPresent()) {
                DamageSources.applyDamage(t, power, spell.getDamageSource(c));
            }
        }
    }

    /** A spear of electricity that jumps on to two more enemies close by. */
    private static void sparkSpear(AnimeSpell spell, ServerLevel sl, LivingEntity c, float power) {
        LivingEntity t = aimed(c, 24);
        if (t == null) return;
        Vec3 from = c.getEyePosition().add(0, -0.3, 0);
        List<LivingEntity> hit = new ArrayList<>();
        hit.add(t);
        for (LivingEntity o : enemies(sl, c, t.position(), 5)) {
            if (hit.size() >= 3) break;
            if (o != t) hit.add(o);
        }
        float damage = power;
        for (LivingEntity o : hit) {
            Vec3 to = o.getBoundingBox().getCenter();
            line(sl, from, to, ParticleTypes.ELECTRIC_SPARK, 5, 0.08);
            if (DamageSources.applyDamage(o, damage, spell.getDamageSource(c))) {
                o.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 4), c);
            }
            from = to;
            damage *= 0.6F;
        }
        sound(sl, c.position(), SoundEvents.TRIDENT_THUNDER, 2.0F);
    }

    private static void thunderfall(AnimeSpell spell, ServerLevel sl, LivingEntity c, float power) {
        LivingEntity t = aimed(c, 32);
        BlockHitResult hit = block(c, 32);
        if (t == null && hit == null) return;
        Vec3 at = t != null ? t.position() : hit.getLocation();
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(sl);
        if (bolt != null) { // only the sight and the sound: no fire, no changed mobs
            bolt.moveTo(at);
            bolt.setVisualOnly(true);
            sl.addFreshEntity(bolt);
        }
        puff(sl, at.add(0, 0.5, 0), ParticleTypes.ELECTRIC_SPARK, 80);
        for (LivingEntity o : enemies(sl, c, at, 3.5)) {
            DamageSources.applyDamage(o, power, spell.getDamageSource(c));
        }
    }

    /** While the sword is out, each swing cuts everything in front within five blocks. */
    private static void slash(ServerLevel sl, ServerPlayer p, Sword sword) {
        long now = sl.getGameTime();
        if (!p.swinging || now < sword.next) return;
        sword.next = now + 12;
        Vec3 look = p.getLookAngle();
        Vec3 eye = p.getEyePosition();
        for (int i = -5; i <= 5; i++) {
            Vec3 dir = look.yRot((float) Math.toRadians(i * 9));
            for (double d = 1.5; d <= 5; d += 0.6) {
                Vec3 at = eye.add(dir.scale(d)).add(0, -0.4, 0);
                sl.sendParticles(sword.trail, at.x, at.y, at.z, 1, 0.03, 0.03, 0.03, 0);
            }
        }
        sound(sl, p.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 0.7F);
        for (LivingEntity t : enemies(sl, p, eye, 5)) {
            Vec3 to = t.getBoundingBox().getCenter().subtract(eye);
            if (to.normalize().dot(look) < 0.5 || !p.hasLineOfSight(t)) continue;
            DamageSources.applyDamage(t, sword.damage, sword.spell.getDamageSource(p));
        }
    }

    private static void line(ServerLevel sl, Vec3 from, Vec3 to, ParticleOptions type, int perBlock, double spread) {
        Vec3 step = to.subtract(from);
        int n = (int) (step.length() * perBlock) + 1;
        for (int i = 0; i <= n; i++) {
            Vec3 p = from.add(step.scale((double) i / n));
            sl.sendParticles(type, p.x, p.y, p.z, 1, spread, spread, spread, 0);
        }
    }

    private static void blast(AnimeSpell spell, ServerLevel sl, LivingEntity c, float power) {
        Vec3 eye = c.getEyePosition();
        HitResult hit = sl.clip(new ClipContext(eye, eye.add(c.getLookAngle().scale(4)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, c));
        Vec3 at = hit.getLocation();
        sl.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 8, 0.8, 0.6, 0.8, 0);
        puff(sl, at, ParticleTypes.FLAME, 50);
        sound(sl, at, SoundEvents.GENERIC_EXPLODE, 1.2F);
        for (LivingEntity t : enemies(sl, c, at, 3.0)) {
            if (DamageSources.applyDamage(t, power, spell.getDamageSource(c))) t.setSecondsOnFire(2);
        }
        push(c, c.getLookAngle().scale(-1.1).add(0, 0.25, 0));
    }

    /** Ice and fire by turns. */
    private static void halfHotCold(AnimeSpell spell, ServerLevel sl, LivingEntity c, int level, float power) {
        boolean fire = c.getPersistentData().getBoolean(FLAME);
        c.getPersistentData().putBoolean(FLAME, !fire);
        Vec3 look = flat(c);
        for (int i = 1; i <= 7; i++) {
            Vec3 p = c.position().add(look.scale(i));
            sl.sendParticles(fire ? ParticleTypes.FLAME : ParticleTypes.SNOWFLAKE, p.x, p.y + 0.6, p.z,
                    12 + i * 2, i * 0.2, 0.4, i * 0.2, 0.02);
        }
        sound(sl, c.position(), fire ? SoundEvents.FIRECHARGE_USE : SoundEvents.GLASS_BREAK, fire ? 0.8F : 0.6F);
        for (LivingEntity t : enemies(sl, c, c.position(), 8.0)) {
            Vec3 to = t.position().subtract(c.position()).multiply(1, 0, 1);
            if (to.lengthSqr() > 0.5 && to.normalize().dot(look) < 0.8) continue;
            if (!DamageSources.applyDamage(t, power, spell.getDamageSource(c))) continue;
            if (fire) {
                t.setSecondsOnFire(3 + level);
            } else {
                t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40 + level * 20, 2), c);
                t.setTicksFrozen(t.getTicksRequiredToFreeze() + 100);
            }
        }
        if (!fire) { // the wall: five wide, three high, four blocks ahead
            Vec3 side = new Vec3(-look.z, 0, look.x);
            Vec3 mid = c.position().add(look.scale(4));
            long end = sl.getGameTime() + 80 + level * 20L;
            for (int x = -2; x <= 2; x++) {
                for (int y = 0; y < 3; y++) {
                    BlockPos pos = BlockPos.containing(mid.x + side.x * x, mid.y + y + 0.1, mid.z + side.z * x);
                    if (sl.getEntitiesOfClass(LivingEntity.class, new AABB(pos)).isEmpty()) {
                        TempIce.get(sl).place(sl, pos, end);
                    }
                }
            }
        }
    }

    private static void whip(AnimeSpell spell, ServerLevel sl, LivingEntity c, float power) {
        LivingEntity t = aimed(c, 24);
        Vec3 from = c.getEyePosition().add(0, -0.3, 0);
        Vec3 to;
        if (t != null) {
            to = t.getBoundingBox().getCenter();
            DamageSources.applyDamage(t, power, spell.getDamageSource(c));
            if (t.getBbHeight() < 4.0F) { // the very large ones are not moved
                push(t, c.position().subtract(t.position()).scale(0.22).add(0, 0.35, 0));
            }
        } else {
            BlockHitResult hit = block(c, 24);
            if (hit == null) return;
            to = hit.getLocation();
            push(c, to.subtract(c.position()).scale(0.17).add(0, 0.3, 0));
        }
        Vec3 step = to.subtract(from);
        int n = (int) (step.length() * 4) + 1;
        for (int i = 0; i <= n; i++) {
            Vec3 p = from.add(step.scale((double) i / n));
            sl.sendParticles(ParticleTypes.SQUID_INK, p.x, p.y, p.z, 1, 0.02, 0.02, 0.02, 0);
        }
        sound(sl, c.position(), SoundEvents.FISHING_BOBBER_THROW, 0.5F);
    }

    private static LivingEntity floating(LivingEntity c) {
        UUID id = FLOATING.get(c.getUUID());
        if (id == null || !(c.level() instanceof ServerLevel sl)) return null;
        return sl.getEntity(id) instanceof LivingEntity t && t.isAlive() && t.hasEffect(MobEffects.LEVITATION) ? t : null;
    }

    /** First cast lifts a target, the next one drops it hard. */
    private static void zeroGravity(ServerLevel sl, LivingEntity c, int level) {
        LivingEntity held = floating(c);
        FLOATING.remove(c.getUUID());
        if (held != null) {
            held.removeEffect(MobEffects.LEVITATION);
            push(held, new Vec3(0, -1.6, 0));
            held.fallDistance = Math.max(held.fallDistance, 4F);
            puff(sl, held.position(), ParticleTypes.CRIT, 30);
            sound(sl, held.position(), SoundEvents.ANVIL_LAND, 1.4F);
            return;
        }
        LivingEntity t = aimed(c, 20);
        if (t == null) return;
        t.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 60 + level * 20, 0), c);
        FLOATING.put(c.getUUID(), t.getUUID());
        puff(sl, t.position().add(0, 1, 0), ParticleTypes.END_ROD, 25);
        sound(sl, t.position(), SoundEvents.SHULKER_SHOOT, 1.5F);
    }

    private static void gate(ServerLevel sl, LivingEntity c, int level) {
        BlockHitResult hit = block(c, 32);
        if (hit == null) return;
        Vec3 at = Vec3.atBottomCenterOf(hit.getBlockPos().relative(hit.getDirection()));
        if (hit.getDirection() == Direction.DOWN) at = at.add(0, -1, 0);
        Gates g = GATES.get(c.getUUID());
        long now = sl.getGameTime();
        if (g == null || g.end < now || g.b != null || g.dim != sl.dimension()) {
            g = new Gates();
            g.dim = sl.dimension();
            g.a = at;
            GATES.put(c.getUUID(), g);
        } else {
            g.b = at;
        }
        g.end = now + (30 + level * 10) * 20L;
        sound(sl, at, SoundEvents.PORTAL_TRIGGER, 1.8F);
    }

    /** The first free place behind the wall ahead, or null. The wall may be 2 + level blocks thick. */
    private static Vec3 through(LivingEntity c, int level) {
        Level l = c.level();
        Vec3 look = flat(c);
        boolean wall = false;
        int thick = 0;
        for (double d = 0.5; d <= 10; d += 0.5) {
            Vec3 to = c.position().add(look.scale(d));
            BlockPos feet = BlockPos.containing(to.x, to.y + 0.1, to.z);
            if (l.getBlockState(feet).getDestroySpeed(l, feet) < 0 || l.getBlockState(feet.above()).getDestroySpeed(l, feet.above()) < 0) {
                return null; // bedrock and the like
            }
            boolean free = l.noCollision(c, c.getBoundingBox().move(to.subtract(c.position())));
            if (!free) {
                if (!wall && d > 3) return null;
                wall = true;
                if (++thick > (2 + level) * 2 + 1) return null;
            } else if (wall) {
                return to;
            }
        }
        return null;
    }

    private static LivingEntity rewindTarget(LivingEntity c) {
        LivingEntity t = aimed(c, 16, true);
        return t instanceof Player ? t : c;
    }

    private static void rewind(ServerLevel sl, LivingEntity c, int level) {
        LivingEntity t = rewindTarget(c);
        ArrayDeque<Spot> h = HISTORY.get(t.getUUID());
        if (h == null) return;
        long wanted = sl.getGameTime() - (3 + level) * 20L;
        Spot found = null;
        for (Spot s : h) { // oldest first: the newest one that is old enough, or else the oldest
            if (s.dim() != sl.dimension()) continue;
            if (found == null || s.time() <= wanted) found = s;
        }
        if (found == null) return;
        puff(sl, t.position().add(0, 1, 0), ParticleTypes.REVERSE_PORTAL, 40);
        t.teleportTo(found.pos().x, found.pos().y, found.pos().z);
        t.fallDistance = 0;
        t.setHealth(Math.min(t.getMaxHealth(), Math.max(t.getHealth(), found.health())));
        puff(sl, found.pos().add(0, 1, 0), ParticleTypes.REVERSE_PORTAL, 40);
        sound(sl, found.pos(), SoundEvents.BEACON_ACTIVATE, 1.6F);
    }

    // ---------------------------------------------------------------- over time

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        Sword sword = SWORDS.get(p.getUUID());
        if (sword != null) {
            ServerLevel sl = p.serverLevel();
            if (!p.isAlive() || sword.dim != sl.dimension() || sl.getGameTime() > sword.end) SWORDS.remove(p.getUUID());
            else slash(sl, p, sword);
        }
        Long armorEnd = ARMOR.get(p.getUUID());
        if (armorEnd != null && (!p.isAlive() || p.level().getGameTime() >= armorEnd)) {
            ARMOR.remove(p.getUUID());
            if (p.isAlive()) { // the armor falls apart when the mana is gone
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 2));
                p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 1));
                p.displayClientMessage(Component.translatable("ui.arcane_additions.anime.armor_break"), true);
            }
        }
        if (p.tickCount % 10 != 0) return;
        if (!p.isAlive()) {
            HISTORY.remove(p.getUUID());
            return;
        }
        ArrayDeque<Spot> h = HISTORY.computeIfAbsent(p.getUUID(), k -> new ArrayDeque<>());
        h.addLast(new Spot(p.level().dimension(), p.position(), p.getHealth(), p.level().getGameTime()));
        while (h.size() > 20) h.removeFirst();
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.level instanceof ServerLevel sl)) return;
        long now = sl.getGameTime();
        TempIce.get(sl).tick(sl);
        ERASING.entrySet().removeIf(en -> en.getValue().dim() == sl.dimension() && !erase(sl, en.getKey(), en.getValue()));
        DECAYS.removeIf(d -> d.dim() == sl.dimension() && !decay(sl, d, now));
        GATES.values().removeIf(g -> g.end < now && g.dim == sl.dimension());
        for (Gates g : GATES.values()) {
            if (g.dim != sl.dimension()) continue;
            if (now % 4 == 0) {
                ring(sl, g.a);
                if (g.b != null) ring(sl, g.b);
            }
            if (g.b != null) {
                pass(sl, g.a, g.b, now);
                pass(sl, g.b, g.a, now);
            }
        }
    }

    /** True while the erasure goes on: the caster has to keep looking at the target. */
    private static boolean erase(ServerLevel sl, UUID casterId, Erase er) {
        if (!(sl.getEntity(casterId) instanceof LivingEntity c) || !(sl.getEntity(er.target()) instanceof LivingEntity t)) return false;
        if (sl.getGameTime() > er.end() || !c.isAlive() || !t.isAlive() || c.distanceTo(t) > 32) return false;
        Vec3 to = t.getBoundingBox().getCenter().subtract(c.getEyePosition()).normalize();
        if (c.getLookAngle().dot(to) < 0.85 || !c.hasLineOfSight(t)) return false;
        if (t instanceof ServerPlayer sp) Utils.serverSideCancelCast(sp);
        else if (t instanceof IMagicEntity m) m.cancelCast();
        if (sl.getGameTime() % 5 == 0) {
            sl.sendParticles(ParticleTypes.CRIMSON_SPORE, t.getX(), t.getY() + t.getBbHeight() + 0.3, t.getZ(), 6, 0.3, 0.1, 0.3, 0);
        }
        return true;
    }

    private static boolean decay(ServerLevel sl, Decay d, long now) {
        int r = (int) ((now - d.start()) / 5);
        if (r > d.radius()) return false;
        if ((now - d.start()) % 5 != 0) return true;
        int n = 8 + r * 10;
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n;
            sl.sendParticles(ParticleTypes.ASH, d.center().x + Math.cos(a) * r, d.center().y + 0.1,
                    d.center().z + Math.sin(a) * r, 4, 0.2, 0.05, 0.2, 0);
            if (i % 3 == 0) {
                sl.sendParticles(ParticleTypes.SMOKE, d.center().x + Math.cos(a) * r, d.center().y + 0.2,
                        d.center().z + Math.sin(a) * r, 1, 0.1, 0.1, 0.1, 0.01);
            }
        }
        if (!(sl.getEntity(d.caster()) instanceof LivingEntity c)) return false;
        for (LivingEntity t : enemies(sl, c, d.center(), r + 0.5)) {
            if (Math.abs(t.getY() - d.center().y) > 2 || t.hasEffect(MobEffects.WITHER)) continue;
            DamageSources.applyDamage(t, d.damage(), d.spell().getDamageSource(c));
            t.addEffect(new MobEffectInstance(MobEffects.WITHER, 80, 1), c);
        }
        return true;
    }

    private static void ring(ServerLevel sl, Vec3 at) {
        for (int i = 0; i < 16; i++) {
            double a = Math.PI * 2 * i / 16;
            sl.sendParticles(ParticleTypes.PORTAL, at.x + Math.cos(a) * 0.6, at.y + 1 + Math.sin(a) * 1.0, at.z,
                    1, 0.02, 0.02, 0.02, 0);
        }
        sl.sendParticles(ParticleTypes.SMOKE, at.x, at.y + 1, at.z, 6, 0.3, 0.5, 0.1, 0);
    }

    private static void pass(ServerLevel sl, Vec3 from, Vec3 to, long now) {
        AABB box = new AABB(from.x - 0.6, from.y, from.z - 0.6, from.x + 0.6, from.y + 2, from.z + 0.6);
        for (LivingEntity t : sl.getEntitiesOfClass(LivingEntity.class, box)) {
            if (GATE_WAIT.getOrDefault(t.getUUID(), 0L) > now || t.getBbHeight() >= 4.0F) continue;
            GATE_WAIT.put(t.getUUID(), now + 40);
            t.teleportTo(to.x, to.y, to.z);
            t.fallDistance = 0;
            sound(sl, to, SoundEvents.ENDERMAN_TELEPORT, 0.8F);
        }
    }

    // ---------------------------------------------------------------- events

    @SubscribeEvent
    public static void onPreCast(SpellPreCastEvent e) {
        Player p = e.getEntity();
        if (p.level().isClientSide) return;
        if (ERASING.values().stream().anyMatch(er -> er.target().equals(p.getUUID()))) {
            e.setCanceled(true);
            p.displayClientMessage(Component.translatable("ui.arcane_additions.anime.erased"), true);
        }
    }

    @SubscribeEvent
    public static void onFall(LivingFallEvent e) {
        if (e.getEntity().getPersistentData().getLong(NOFALL) > e.getEntity().level().getGameTime()) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onAttack(LivingAttackEvent e) {
        LivingEntity t = e.getEntity();
        if (!t.level().isClientSide && t.getPersistentData().getLong(PHASE) > t.level().getGameTime()) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent e) {
        if (e.getLevel() instanceof ServerLevel sl && TempIce.get(sl).take(e.getPos())) {
            e.setCanceled(true);
            sl.removeBlock(e.getPos(), false);
        }
    }

    @SubscribeEvent
    public static void onStop(ServerStoppedEvent e) {
        HISTORY.clear();
        SWORDS.clear();
        ARMOR.clear();
        ERASING.clear();
        GATES.clear();
        FLOATING.clear();
        GATE_WAIT.clear();
        DECAYS.clear();
    }

    // ---------------------------------------------------------------- helpers

    public static boolean friendly(LivingEntity c, Entity o) {
        if (o == c || c.isAlliedTo(o)) return true;
        if (o instanceof OwnableEntity pet && c.getUUID().equals(pet.getOwnerUUID())) return true;
        if (o instanceof DoubleEntity d && c.getUUID().equals(d.ownerId())) return true;
        return DamageSources.isFriendlyFireBetween(c, o);
    }

    private static List<LivingEntity> enemies(ServerLevel sl, LivingEntity c, Vec3 at, double radius) {
        return sl.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(radius),
                o -> o.isAlive() && !friendly(c, o) && o.getBoundingBox().getCenter().distanceTo(at) <= radius + 1);
    }

    private static LivingEntity aimed(LivingEntity c, double range) {
        return aimed(c, range, false);
    }

    private static LivingEntity aimed(LivingEntity c, double range, boolean friendsToo) {
        Vec3 from = c.getEyePosition();
        HitResult wall = c.level().clip(new ClipContext(from, from.add(c.getLookAngle().scale(range)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, c));
        Vec3 to = wall.getLocation();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(c, from, to, new AABB(from, to).inflate(1),
                o -> o instanceof LivingEntity && o.isAlive() && !o.isSpectator() && (friendsToo || !friendly(c, o)),
                from.distanceToSqr(to));
        return hit == null ? null : (LivingEntity) hit.getEntity();
    }

    private static BlockHitResult block(LivingEntity c, double range) {
        Vec3 from = c.getEyePosition();
        BlockHitResult hit = c.level().clip(new ClipContext(from, from.add(c.getLookAngle().scale(range)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, c));
        return hit.getType() == HitResult.Type.BLOCK ? hit : null;
    }

    private static Vec3 flat(LivingEntity c) {
        return Vec3.directionFromRotation(0, c.getYRot());
    }

    /** Throws something through the air; it takes no fall damage for a few seconds (a player only). */
    private static void push(LivingEntity t, Vec3 motion) {
        t.setDeltaMovement(motion);
        t.hurtMarked = true;
        if (t instanceof Player && motion.y > -1) {
            t.fallDistance = 0;
            t.getPersistentData().putLong(NOFALL, t.level().getGameTime() + 80);
        }
    }

    private static void puff(ServerLevel sl, Vec3 at, ParticleOptions type, int count) {
        sl.sendParticles(type, at.x, at.y, at.z, count, 0.5, 0.6, 0.5, 0.08);
    }

    private static void sound(ServerLevel sl, Vec3 at, SoundEvent s, float pitch) {
        sl.playSound(null, at.x, at.y, at.z, s, SoundSource.PLAYERS, 0.9F, pitch);
    }
}
