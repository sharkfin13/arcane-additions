package com.arcane.additions;

import com.arcane.additions.spells.AddonSpells;
import io.redspace.ironsspellbooks.api.events.SpellOnCastEvent;
import io.redspace.ironsspellbooks.api.events.SpellPreCastEvent;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.damage.DamageSources;
import io.redspace.ironsspellbooks.network.ClientboundSyncMana;
import io.redspace.ironsspellbooks.setup.Messages;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;
import java.util.UUID;

/** All the shared mechanics of this addon live here (state is kept in entity persistent data). */
@Mod.EventBusSubscriber(modid = ArcaneAdditions.MODID)
public class ArcaneHandler {
    // Borrowed Time
    public static final String DEBT_END = "aa_debt_end";
    public static final String DEBT_SUM = "aa_debt_sum";
    public static final String DEBT_RATIO = "aa_debt_ratio";
    // Overcharge
    public static final String OVER_END = "aa_over_end";
    public static final String OVER_BONUS = "aa_over_bonus";
    // Resonance Stake
    public static final String STAKE_END = "aa_stake_end";
    public static final String STAKE_CHARGES = "aa_stake_charges";
    public static final String STAKE_POWER = "aa_stake_power";
    public static final String STAKE_X = "aa_stake_x";
    public static final String STAKE_Y = "aa_stake_y";
    public static final String STAKE_Z = "aa_stake_z";
    public static final String STAKE_DIM = "aa_stake_dim";
    // Price of Silence
    public static final String SILENCE_END = "aa_silence_end";
    public static final String SILENCE_BONUS = "aa_silence_bonus";
    public static final String BOOST_END = "aa_boost_end";
    public static final String BOOST_BONUS = "aa_boost_bonus";

    /** Prevents our own extra damage from triggering the mechanics again. */
    private static boolean busy = false;
    /** True while the Resonance Stake is copying a spell, so the copy cannot trigger another copy. */
    private static boolean copying = false;

    public static void syncMana(ServerPlayer player) {
        Messages.sendToPlayer(new ClientboundSyncMana(MagicData.getPlayerMagicData(player)), player);
    }

    @SubscribeEvent
    public static void onHurt(LivingHurtEvent e) {
        LivingEntity victim = e.getEntity();
        if (victim.level().isClientSide || busy) return;
        CompoundTag t = victim.getPersistentData();
        long now = victim.level().getGameTime();

        // Borrowed Time: the damage is stored instead of taken.
        if (t.getLong(DEBT_END) > now) {
            t.putFloat(DEBT_SUM, t.getFloat(DEBT_SUM) + e.getAmount());
            e.setCanceled(true);
            return;
        }
    }

    @SubscribeEvent
    public static void onTick(LivingEvent.LivingTickEvent e) {
        LivingEntity v = e.getEntity();
        if (v.level().isClientSide) return;
        CompoundTag t = v.getPersistentData();
        long now = v.level().getGameTime();

        // Borrowed Time: repay the stored damage (never lethal).
        if (t.contains(DEBT_END) && now >= t.getLong(DEBT_END)) {
            float pay = t.getFloat(DEBT_SUM) * t.getFloat(DEBT_RATIO);
            t.remove(DEBT_END);
            t.remove(DEBT_SUM);
            t.remove(DEBT_RATIO);
            pay = Math.min(pay, v.getHealth() - 1f);
            if (pay > 0 && v.isAlive()) {
                busy = true;
                try {
                    v.invulnerableTime = 0;
                    v.hurt(v.damageSources().magic(), pay);
                } finally {
                    busy = false;
                }
            }
        }

        // Price of Silence: when the silence ends, the boost starts.
        if (t.contains(SILENCE_END) && now >= t.getLong(SILENCE_END)) {
            t.remove(SILENCE_END);
            t.putLong(BOOST_END, now + 300);
            t.putInt(BOOST_BONUS, t.getInt(SILENCE_BONUS));
            t.remove(SILENCE_BONUS);
            if (v instanceof ServerPlayer sp) {
                sp.displayClientMessage(Component.translatable("ui.arcane_additions.silence_over"), true);
            }
        }
    }

    /** Price of Silence: no spells while silenced. */
    @SubscribeEvent
    public static void onSpellPreCast(SpellPreCastEvent e) {
        Player p = e.getEntity();
        if (p.level().isClientSide) return;
        if (p.getPersistentData().getLong(SILENCE_END) > p.level().getGameTime()) {
            e.setCanceled(true);
            if (p instanceof ServerPlayer sp) {
                sp.displayClientMessage(Component.translatable("ui.arcane_additions.silenced"), true);
            }
        }
    }

    @SubscribeEvent
    public static void onSpellCast(SpellOnCastEvent e) {
        Player p = e.getEntity();
        if (p.level().isClientSide) return;
        CompoundTag t = p.getPersistentData();
        long now = p.level().getGameTime();
        String id = e.getSpellId();

        // Overcharge: the next spell is stronger but costs double mana.
        if (t.getLong(OVER_END) > now && !id.equals(ArcaneAdditions.MODID + ":overcharge")) {
            e.setSpellLevel(e.getSpellLevel() + t.getInt(OVER_BONUS));
            e.setManaCost(e.getManaCost() * 2);
            t.remove(OVER_END);
            t.remove(OVER_BONUS);
        }

        // Price of Silence: the first spell after the silence is stronger and cheaper.
        if (t.getLong(BOOST_END) > now) {
            e.setSpellLevel(e.getSpellLevel() + t.getInt(BOOST_BONUS));
            e.setManaCost(e.getManaCost() / 2);
            t.remove(BOOST_END);
            t.remove(BOOST_BONUS);
        }

        // Resonance Stake: casting near the stake makes the stake cast the very same spell
        // (same spell, same level) from its own position, aimed at the closest enemy.
        if (!copying && t.getLong(STAKE_END) > now && t.getInt(STAKE_CHARGES) > 0
                && !id.equals(ArcaneAdditions.MODID + ":resonance_stake")
                && p.level().dimension().location().toString().equals(t.getString(STAKE_DIM))) {
            double sx = t.getDouble(STAKE_X), sy = t.getDouble(STAKE_Y), sz = t.getDouble(STAKE_Z);
            if (p.distanceToSqr(sx, sy, sz) <= 14 * 14) {
                Vec3 stake = new Vec3(sx, sy, sz);
                LivingEntity best = null;
                double bestDist = Double.MAX_VALUE;
                for (LivingEntity o : p.level().getEntitiesOfClass(LivingEntity.class,
                        new AABB(sx - 10, sy - 6, sz - 10, sx + 10, sy + 6, sz + 10))) {
                    if (o == p || !o.isAlive() || DamageSources.isFriendlyFireBetween(p, o)) continue;
                    double d = o.position().distanceToSqr(stake);
                    if (d < bestDist) {
                        bestDist = d;
                        best = o;
                    }
                }
                AbstractSpell spell = SpellRegistry.getSpell(id);
                if (best != null && spell != null && spell != SpellRegistry.none()) {
                    echoSpell(p, spell, e.getSpellLevel(), stake, best);
                    int left = t.getInt(STAKE_CHARGES) - 1;
                    if (left <= 0) {
                        t.remove(STAKE_END);
                        t.remove(STAKE_CHARGES);
                    } else {
                        t.putInt(STAKE_CHARGES, left);
                    }
                }
            }
        }
    }

    /**
     * Casts the same spell from the stake: the caster is moved to the stake for a moment, turned toward the
     * target, the spell's effect is run, then the caster is put back exactly where they were.
     */
    private static void echoSpell(Player p, AbstractSpell spell, int spellLevel, Vec3 stake, LivingEntity target) {
        Vec3 oldPos = p.position();
        float oldYaw = p.getYRot();
        float oldPitch = p.getXRot();
        float oldHead = p.getYHeadRot();

        Vec3 eye = new Vec3(stake.x, stake.y + 0.8, stake.z);
        Vec3 to = target.position().add(0, target.getBbHeight() / 2, 0);
        Vec3 d = to.subtract(eye);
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
