package com.arcane.additions;

import io.redspace.ironsspellbooks.api.events.SpellOnCastEvent;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.damage.DamageSources;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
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
 * spell, at the same level, from its own position at the enemy closest to it, and then vanishes.
 * With an Epic or higher scarecrow spell, a scarecrow with no enemy near it fires at the spot the caster is looking at.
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
    /** On the caster: true when the scarecrows may fire at the caster's look point (Epic or higher). */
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
        long now = sl.getGameTime();
        if (now % 40 != 0) return;
        List<Entity> expired = new ArrayList<>();
        for (Entity en : sl.getAllEntities()) {
            if (en instanceof Display.BlockDisplay) {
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
        // Where the caster is looking, found once: the point every aiming scarecrow fires at.
        Vec3 lookPoint = null;
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            Vec3 stake = new Vec3(entry.getDouble("x"), entry.getDouble("y"), entry.getDouble("z"));
            Vec3 aim = null;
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
                    aim = target.position().add(0, target.getBbHeight() / 2, 0);
                } else if (mayAim) {
                    if (lookPoint == null) {
                        lookPoint = Utils.getTargetBlock(sl, p, ClipContext.Fluid.NONE, 40).getLocation();
                    }
                    aim = lookPoint;
                }
            }
            if (aim == null) {
                // Out of range, or nothing to shoot at: this scarecrow waits for the next spell.
                keep.add(entry);
                continue;
            }
            echoSpell(p, spell, level, stake, aim);
            removeOne(sl, base, entry);
        }
        if (keep.isEmpty()) {
            forget(t);
        } else {
            t.put(LIST_KEY, keep);
        }
    }

    /**
     * Casts the same spell from the stake: the caster is moved to the stake for a moment, turned toward the
     * aim point, the spell's effect is run, then the caster is put back exactly where they were.
     */
    private static void echoSpell(Player p, AbstractSpell spell, int spellLevel, Vec3 stake, Vec3 aim) {
        Vec3 oldPos = p.position();
        float oldYaw = p.getYRot();
        float oldPitch = p.getXRot();
        float oldHead = p.getYHeadRot();

        Vec3 eye = new Vec3(stake.x, stake.y + 0.8, stake.z);
        Vec3 d = aim.subtract(eye);
        double horizontal = Math.sqrt(d.x * d.x + d.z * d.z);
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, horizontal));

        if (p.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.END_ROD, stake.x, stake.y + 0.5, stake.z, 20, 0.2, 0.5, 0.2, 0.05);
            sl.sendParticles(ParticleTypes.REVERSE_PORTAL, stake.x, stake.y + 0.5, stake.z, 25, 0.3, 0.5, 0.3, 0.1);
        }

        copying = true;
        try {
            p.setPos(stake.x, eye.y - p.getEyeHeight(), stake.z);
            p.setYRot(yaw);
            p.setXRot(pitch);
            p.setYHeadRot(yaw);
            spell.onCast(p.level(), spellLevel, p, CastSource.NONE, MagicData.getPlayerMagicData(p));
        } catch (Exception ignored) {
            // A spell that cannot be copied this way is simply skipped.
        } finally {
            p.setPos(oldPos.x, oldPos.y, oldPos.z);
            p.setYRot(oldYaw);
            p.setXRot(oldPitch);
            p.setYHeadRot(oldHead);
            copying = false;
        }
    }
}
