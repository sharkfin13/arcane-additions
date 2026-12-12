package com.arcane.additions;

import io.redspace.ironsspellbooks.api.events.SpellOnCastEvent;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.CastType;
import io.redspace.ironsspellbooks.api.spells.ICastData;
import io.redspace.ironsspellbooks.capabilities.magic.TargetEntityCastData;
import io.redspace.ironsspellbooks.entity.spells.AbstractConeProjectile;
import io.redspace.ironsspellbooks.damage.DamageSources;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;

/**
 * The scarecrows of the Resonance Scarecrow spell. A caster can have several at once (the number depends on the
 * rarity of the spell level). Each one is built from block display entities (they are not living entities, so
 * spells and mobs cannot target, hit or break them).
 * When the caster casts any other spell, every scarecrow within 14 blocks of them copies it: it casts the very same
 * spell, at the same level, from its own position at the enemy closest to it, and then vanishes (for a continuous
 * spell such as a beam, once the spell is over).
 * With an Epic or higher scarecrow spell, a scarecrow with no enemy near it fires the way the caster is facing.
 * Scarecrows that are not used vanish when their time runs out.
 */
@Mod.EventBusSubscriber(modid = ArcaneAdditions.MODID)
public class StakeStandHandler {
    /** On the caster: the tag that all parts of all their scarecrows share. */
    public static final String STAND_KEY = "aa_stake_stand";
    /** On the caster: the list of scarecrow positions (x, y, z, index), the end time and the dimension. */
    public static final String LIST_KEY = "aa_scarecrows";
    public static final String END_KEY = "aa_scarecrows_end";
    public static final String DIM_KEY = "aa_scarecrows_dim";
    /** On the caster: true when the scarecrows may fire the way the caster faces (Epic or higher). */
    public static final String AIM_KEY = "aa_scarecrows_aim";
    /** On each scarecrow part: game time when it must disappear. */
    public static final String STAND_END = "aa_stand_end";

    /** Prevents a copied spell from being copied again. */
    private static boolean copying = false;

    /** The tag that marks the parts of one particular scarecrow. */
    public static String partTag(String base, int index) {
        return base + "_" + index;
    }

    @SubscribeEvent
    public static void onTick(LivingEvent.LivingTickEvent e) {
        LivingEntity v = e.getEntity();
        if (v.level().isClientSide) return;
        CompoundTag t = v.getPersistentData();
        if (t.contains(LIST_KEY) && v.level() instanceof ServerLevel sl && sl.getGameTime() >= t.getLong(END_KEY)) {
            clear(sl, v);
        }
    }

    /** Safety net: every two seconds, remove scarecrow parts that outlived their time (for example after a logout). */
    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.level instanceof ServerLevel sl)) return;
        tickEchoes(sl);
        long now = sl.getGameTime();
        if (now % 40 != 0) return;
        List<Entity> expired = new ArrayList<>();
        for (Entity en : sl.getAllEntities()) {
            if (en instanceof ArmorStand && en.getTags().contains(PROXY_TAG) && !isActiveProxy(en)) {
                expired.add(en);
            } else if (en instanceof Display.BlockDisplay) {
                CompoundTag d = en.getPersistentData();
                if (d.contains(STAND_END) && now >= d.getLong(STAND_END)) {
                    expired.add(en);
                }
            }
        }
        for (Entity en : expired) {
            en.discard();
        }
    }

    private static void forget(CompoundTag t) {
        t.remove(LIST_KEY);
        t.remove(END_KEY);
        t.remove(DIM_KEY);
        t.remove(AIM_KEY);
        t.remove(STAND_KEY);
    }

    /** Removes every scarecrow of the caster with a puff of particles. */
    public static void clear(ServerLevel sl, LivingEntity caster) {
        CompoundTag t = caster.getPersistentData();
        ListTag list = t.getList(LIST_KEY, 10);
        String base = t.getString(STAND_KEY);
        for (int i = 0; i < list.size(); i++) {
            removeOne(sl, base, list.getCompound(i));
        }
        forget(t);
    }

    private static void removeOne(ServerLevel sl, String base, CompoundTag entry) {
        if (base.isEmpty()) return;
        double x = entry.getDouble("x"), y = entry.getDouble("y"), z = entry.getDouble("z");
        String tag = partTag(base, entry.getInt("i"));
        List<Display.BlockDisplay> parts = sl.getEntitiesOfClass(Display.BlockDisplay.class,
                new AABB(x - 3, y - 2, z - 3, x + 3, y + 4, z + 3), p -> p.getTags().contains(tag));
        for (Display.BlockDisplay p : parts) {
            p.discard();
        }
        sl.sendParticles(ParticleTypes.POOF, x, y + 1.0, z, 15, 0.3, 0.5, 0.3, 0.02);
        sl.sendParticles(ParticleTypes.END_ROD, x, y + 1.0, z, 12, 0.3, 0.5, 0.3, 0.05);
    }

    /** When the caster casts a spell, every scarecrow near them casts a copy of it. */
    @SubscribeEvent
    public static void onSpellCast(SpellOnCastEvent e) {
        Player p = e.getEntity();
        if (p.level().isClientSide || copying || !(p.level() instanceof ServerLevel sl)) return;
        CompoundTag t = p.getPersistentData();
        if (!t.contains(LIST_KEY) || t.getLong(END_KEY) <= sl.getGameTime()) return;
        String id = e.getSpellId();
        if (id.equals(ArcaneAdditions.MODID + ":resonance_stake")) return;
        if (!sl.dimension().location().toString().equals(t.getString(DIM_KEY))) return;
        AbstractSpell spell = SpellRegistry.getSpell(id);
        if (spell == null || spell == SpellRegistry.none()) return;

        String base = t.getString(STAND_KEY);
        boolean mayAim = t.getBoolean(AIM_KEY);
        ListTag list = t.getList(LIST_KEY, 10);
        ListTag keep = new ListTag();
        int level = e.getSpellLevel();
        // The way the caster is facing: every aiming scarecrow fires the same way (parallel to the caster's view).
        Vec3 lookDir = p.getLookAngle();
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            Vec3 stake = new Vec3(entry.getDouble("x"), entry.getDouble("y"), entry.getDouble("z"));
            Vec3 aim = null;
            LivingEntity aimTarget = null;
            if (p.distanceToSqr(stake) <= 14 * 14) {
                LivingEntity target = null;
                double best = Double.MAX_VALUE;
                for (LivingEntity o : sl.getEntitiesOfClass(LivingEntity.class,
                        new AABB(stake.x - 10, stake.y - 6, stake.z - 10, stake.x + 10, stake.y + 6, stake.z + 10))) {
                    if (o == p || !o.isAlive() || DamageSources.isFriendlyFireBetween(p, o)) continue;
                    double d = o.position().distanceToSqr(stake);
                    if (d < best) {
                        best = d;
                        target = o;
                    }
                }
                if (target != null) {
                    aimTarget = target;
                    aim = target.position().add(0, target.getBbHeight() / 2, 0);
                } else if (mayAim) {
                    // A point on the ground where the caster looks would send the shot down at the ground from a
                    // scarecrow that stands higher or nearer; a point far along the same direction keeps it level.
                    aim = new Vec3(stake.x, stake.y + 0.8, stake.z).add(lookDir.scale(40));
                }
            }
            if (aim == null) {
                // Out of range, or nothing to shoot at: this scarecrow waits for the next spell.
                keep.add(entry);
                continue;
            }
            // A continuous spell (a beam or a breath) keeps its scarecrow standing until the spell is over.
            if (!echoSpell(p, spell, level, stake, aim, aimTarget, base, entry)) {
                removeOne(sl, base, entry);
            }
        }
        if (keep.isEmpty()) {
            forget(t);
        } else {
            t.put(LIST_KEY, keep);
        }
    }

    /** A copied spell that is still running (continuous spells such as beams and breaths last several seconds). */
    private static final class Echo {
        final Player caster;
        final AbstractSpell spell;
        final int level;
        final Vec3 stake;
        final Vec3 aim;
        final LivingEntity target;
        ICastData castData;
        int remaining;
        int age;
        /** Beam entities (cones) of this copy and the invisible stand that stands in for the caster as their owner. */
        final List<AbstractConeProjectile> cones = new ArrayList<>();
        ArmorStand proxy;
        /** The scarecrow to remove when this copy is over (null when it was removed at once). */
        String standBase;
        CompoundTag standEntry;

        Echo(Player caster, AbstractSpell spell, int level, Vec3 stake, Vec3 aim, LivingEntity target) {
            this.caster = caster;
            this.spell = spell;
            this.level = level;
            this.stake = stake;
            this.aim = aim;
            this.target = target;
        }
    }

    private static final List<Echo> ECHOES = new ArrayList<>();
    /** Iron's Spells calls onCast of a continuous spell once per this many ticks. */
    private static final int CONTINUOUS_INTERVAL = 10;

    /**
     * Casts the same spell from the stake: the caster is moved to the stake for a moment, turned toward the
     * aim point, the spell is run the way Iron's Spells runs it (pre-cast check that picks the target, pre-cast,
     * cast; for continuous spells also every tick of the cast), then the caster is put back exactly where they were.
     * Returns true when the copy keeps running (the scarecrow is then removed when it ends).
     */
    private static boolean echoSpell(Player p, AbstractSpell spell, int spellLevel, Vec3 stake, Vec3 aim, LivingEntity target,
                                     String standBase, CompoundTag standEntry) {
        if (p.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.END_ROD, stake.x, stake.y + 0.5, stake.z, 20, 0.2, 0.5, 0.2, 0.05);
            sl.sendParticles(ParticleTypes.REVERSE_PORTAL, stake.x, stake.y + 0.5, stake.z, 25, 0.3, 0.5, 0.3, 0.1);
        }
        Echo echo = new Echo(p, spell, spellLevel, stake, aim, target);
        boolean continuous = false;
        try {
            continuous = spell.getCastType() == CastType.CONTINUOUS;
            if (continuous) {
                echo.remaining = Math.max(CONTINUOUS_INTERVAL, Math.min(120, spell.getEffectiveCastTime(spellLevel, p)));
            }
        } catch (Throwable ignored) {
            continuous = false;
        }
        step(echo, true);
        if (continuous && echo.remaining > 0) {
            if (p.level() instanceof ServerLevel sl) {
                adoptCones(sl, echo);
            }
            echo.standBase = standBase;
            echo.standEntry = standEntry;
            ECHOES.add(echo);
            return true;
        }
        return false;
    }

    private static final String PROXY_TAG = "aa_echo_proxy";

    private static boolean isActiveProxy(Entity en) {
        for (Echo echo : ECHOES) {
            if (echo.proxy == en) return true;
        }
        return false;
    }

    /**
     * Beams (cones of fire, cold, lightning, breath) follow their owner every tick, so left alone they would be
     * drawn at the caster instead of the scarecrow. They are handed to an invisible stand placed at the scarecrow.
     */
    private static void adoptCones(ServerLevel sl, Echo echo) {
        try {
            AABB box = new AABB(echo.stake, echo.stake).inflate(8);
            List<AbstractConeProjectile> found = sl.getEntitiesOfClass(AbstractConeProjectile.class, box,
                    c -> c.getOwner() == echo.caster && c.tickCount == 0);
            if (found.isEmpty()) return;
            ArmorStand stand = new ArmorStand(sl, echo.stake.x, echo.stake.y, echo.stake.z);
            stand.setInvisible(true);
            stand.setNoGravity(true);
            stand.setInvulnerable(true);
            stand.setSilent(true);
            stand.addTag(PROXY_TAG);
            echo.proxy = stand;
            placeProxy(echo);
            sl.addFreshEntity(stand);
            for (AbstractConeProjectile c : found) {
                c.setOwner(stand);
                echo.cones.add(c);
            }
            // The players' screens still think the caster owns these beams (and draw them there): send the beams
            // again, now that their owner is the stand, so the screens replace them.
            for (ServerPlayer viewer : sl.players()) {
                if (viewer.distanceToSqr(echo.stake) > 128 * 128) continue;
                for (AbstractConeProjectile c : found) {
                    viewer.connection.send(c.getAddEntityPacket());
                }
            }
        } catch (Throwable ignored) {
            // No beams to hand over: the copy keeps running the plain way.
        }
    }

    /** Puts the stand at the scarecrow, turned toward the enemy (or the original aim point). */
    private static void placeProxy(Echo echo) {
        ArmorStand stand = echo.proxy;
        if (stand == null) return;
        Vec3 aim = echo.aim;
        if (echo.target != null && echo.target.isAlive()) {
            aim = echo.target.position().add(0, echo.target.getBbHeight() / 2, 0);
        }
        Vec3 eye = new Vec3(echo.stake.x, echo.stake.y + 0.8, echo.stake.z);
        Vec3 d = aim.subtract(eye);
        double horizontal = Math.sqrt(d.x * d.x + d.z * d.z);
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, horizontal));
        stand.moveTo(echo.stake.x, eye.y - stand.getEyeHeight(), echo.stake.z, yaw, pitch);
        stand.setYHeadRot(yaw);
    }

    private static void finish(Echo echo) {
        for (AbstractConeProjectile c : echo.cones) {
            c.discard();
        }
        echo.cones.clear();
        if (echo.proxy != null) {
            echo.proxy.discard();
            echo.proxy = null;
        }
        try {
            if (echo.castData != null) echo.castData.reset();
        } catch (Throwable ignored) {
            // Nothing left to clean up.
        }
        if (echo.standBase != null && echo.caster.level() instanceof ServerLevel sl) {
            removeOne(sl, echo.standBase, echo.standEntry);
            echo.standBase = null;
        }
    }

    /** What the scarecrow's beams do must not hurt the caster or the caster's friends. */
    @SubscribeEvent
    public static void onAttack(LivingAttackEvent e) {
        Entity src = e.getSource().getEntity();
        if (src == null || !src.getTags().contains(PROXY_TAG)) return;
        for (Echo echo : ECHOES) {
            if (echo.proxy == src) {
                if (e.getEntity() == echo.caster || DamageSources.isFriendlyFireBetween(echo.caster, e.getEntity())) {
                    e.setCanceled(true);
                }
                return;
            }
        }
    }

    private static void tickEchoes(ServerLevel sl) {
        if (ECHOES.isEmpty()) return;
        List<Echo> done = new ArrayList<>();
        for (Echo echo : new ArrayList<>(ECHOES)) {
            if (echo.caster.level() != sl) continue;
            if (echo.caster.isRemoved() || !echo.caster.isAlive() || echo.remaining <= 0) {
                done.add(echo);
                continue;
            }
            echo.age++;
            if (!echo.cones.isEmpty()) {
                // The beams do their own work from the stand; just keep it aimed and re-arm their damage.
                placeProxy(echo);
                if (echo.age % CONTINUOUS_INTERVAL == 0) {
                    for (AbstractConeProjectile c : echo.cones) {
                        c.setDealDamageActive();
                    }
                }
            } else {
                step(echo, false);
            }
            echo.remaining--;
            if (echo.remaining <= 0) done.add(echo);
        }
        for (Echo echo : done) {
            finish(echo);
        }
        ECHOES.removeAll(done);
    }

    /** One run of the copy with the caster standing at the stake. {@code first} is the cast start. */
    private static void step(Echo echo, boolean first) {
        Player p = echo.caster;
        Vec3 oldPos = p.position();
        float oldYaw = p.getYRot();
        float oldPitch = p.getXRot();
        float oldHead = p.getYHeadRot();
        MagicData md = MagicData.getPlayerMagicData(p);
        ICastData oldData = md.getAdditionalCastData();

        Vec3 eye = new Vec3(echo.stake.x, echo.stake.y + 0.8, echo.stake.z);
        Vec3 d = echo.aim.subtract(eye);
        double horizontal = Math.sqrt(d.x * d.x + d.z * d.z);
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, horizontal));

        copying = true;
        try {
            p.setPos(echo.stake.x, eye.y - p.getEyeHeight(), echo.stake.z);
            p.setYRot(yaw);
            p.setXRot(pitch);
            p.setYHeadRot(yaw);
            if (first) {
                md.setAdditionalCastData(null); // not reset(): the caster's own data must stay intact
                boolean ok = echo.spell.checkPreCastConditions(p.level(), echo.level, p, md);
                if (!ok && echo.target != null) {
                    // The pre-cast check found nothing in view: give the spell the enemy the scarecrow picked.
                    md.setAdditionalCastData(new TargetEntityCastData(echo.target));
                }
                echo.spell.onServerPreCast(p.level(), echo.level, p, md);
            } else {
                md.setAdditionalCastData(echo.castData);
            }
            if (first || echo.age % CONTINUOUS_INTERVAL == 0) {
                echo.spell.onCast(p.level(), echo.level, p, CastSource.NONE, md);
            }
            if (!first || echo.remaining > 0) {
                echo.spell.onServerCastTick(p.level(), echo.level, p, md);
            }
            echo.castData = md.getAdditionalCastData();
        } catch (Throwable ignored) {
            // A spell that cannot be copied this way is simply skipped.
            echo.remaining = 0;
        } finally {
            md.setAdditionalCastData(oldData);
            p.setPos(oldPos.x, oldPos.y, oldPos.z);
            p.setYRot(oldYaw);
            p.setXRot(oldPitch);
            p.setYHeadRot(oldHead);
            copying = false;
        }
    }
}
