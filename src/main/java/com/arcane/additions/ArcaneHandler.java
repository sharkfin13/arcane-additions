package com.arcane.additions;

import com.arcane.additions.spells.AddonSpells;
import io.redspace.ironsspellbooks.api.events.SpellOnCastEvent;
import io.redspace.ironsspellbooks.damage.DamageSources;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;
import java.util.UUID;

/** All the shared mechanics of this addon live here (state is kept in entity persistent data). */
@Mod.EventBusSubscriber(modid = ArcaneAdditions.MODID)
public class ArcaneHandler {
    public static final String CHAIN_END = "aa_chain_end";
    public static final String CHAIN_GROUP = "aa_chain_group";
    public static final String CHAIN_SHARE = "aa_chain_share";
    public static final String ECHO_END = "aa_echo_end";
    public static final String ECHO_SUM = "aa_echo_sum";
    public static final String ECHO_RATIO = "aa_echo_ratio";
    public static final String ECHO_BY = "aa_echo_by";
    public static final String DEBT_END = "aa_debt_end";
    public static final String DEBT_SUM = "aa_debt_sum";
    public static final String DEBT_RATIO = "aa_debt_ratio";
    public static final String OVER_END = "aa_over_end";
    public static final String OVER_BONUS = "aa_over_bonus";

    /** Prevents our own extra damage from triggering the mechanics again. */
    private static boolean busy = false;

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
        // Echo Mark: record the damage to replay later.
        if (t.getLong(ECHO_END) > now) {
            t.putFloat(ECHO_SUM, t.getFloat(ECHO_SUM) + e.getAmount());
        }
        // Soul Chain: share the damage with every other chained entity of the same group.
        if (t.getLong(CHAIN_END) > now) {
            String group = t.getString(CHAIN_GROUP);
            if (group.isEmpty()) return;
            float share = t.getFloat(CHAIN_SHARE);
            float amount = e.getAmount() * share;
            List<LivingEntity> others = victim.level().getEntitiesOfClass(LivingEntity.class,
                    victim.getBoundingBox().inflate(48),
                    o -> o != victim && o.isAlive()
                            && o.getPersistentData().getLong(CHAIN_END) > now
                            && group.equals(o.getPersistentData().getString(CHAIN_GROUP)));
            busy = true;
            try {
                for (LivingEntity o : others) {
                    o.invulnerableTime = 0;
                    o.hurt(e.getSource(), amount);
                    if (victim.level() instanceof ServerLevel sl) {
                        sl.sendParticles(ParticleTypes.SOUL, o.getX(), o.getY() + o.getBbHeight() / 2, o.getZ(), 6, 0.3, 0.3, 0.3, 0.02);
                    }
                }
            } finally {
                busy = false;
            }
        }
    }

    @SubscribeEvent
    public static void onTick(LivingEvent.LivingTickEvent e) {
        LivingEntity v = e.getEntity();
        if (v.level().isClientSide) return;
        CompoundTag t = v.getPersistentData();
        if (!t.contains(ECHO_END) && !t.contains(DEBT_END)) return;
        long now = v.level().getGameTime();

        if (t.contains(ECHO_END) && now >= t.getLong(ECHO_END)) {
            float amount = t.getFloat(ECHO_SUM) * t.getFloat(ECHO_RATIO);
            String by = t.getString(ECHO_BY);
            t.remove(ECHO_END);
            t.remove(ECHO_SUM);
            t.remove(ECHO_RATIO);
            t.remove(ECHO_BY);
            if (amount > 0 && v.isAlive()) {
                Player caster = null;
                try {
                    if (!by.isEmpty()) caster = v.level().getPlayerByUUID(UUID.fromString(by));
                } catch (IllegalArgumentException ignored) {
                }
                busy = true;
                try {
                    v.invulnerableTime = 0;
                    if (caster != null) {
                        DamageSources.applyDamage(v, amount, AddonSpells.ECHO_MARK.get().getDamageSource(caster));
                    } else {
                        v.hurt(v.damageSources().magic(), amount);
                    }
                } finally {
                    busy = false;
                }
                if (v.level() instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.REVERSE_PORTAL, v.getX(), v.getY() + v.getBbHeight() / 2, v.getZ(), 40, 0.4, 0.6, 0.4, 0.2);
                }
            }
        }

        if (t.contains(DEBT_END) && now >= t.getLong(DEBT_END)) {
            float pay = t.getFloat(DEBT_SUM) * t.getFloat(DEBT_RATIO);
            t.remove(DEBT_END);
            t.remove(DEBT_SUM);
            t.remove(DEBT_RATIO);
            // The repayment never kills: it leaves at least half a heart.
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
    }

    /** Overcharge: the next spell is stronger but costs double mana. */
    @SubscribeEvent
    public static void onSpellCast(SpellOnCastEvent e) {
        Player p = e.getEntity();
        if (p.level().isClientSide) return;
        CompoundTag t = p.getPersistentData();
        if (t.getLong(OVER_END) > p.level().getGameTime()
                && !e.getSpellId().equals(ArcaneAdditions.MODID + ":overcharge")) {
            e.setSpellLevel(e.getSpellLevel() + t.getInt(OVER_BONUS));
            e.setManaCost(e.getManaCost() * 2);
            t.remove(OVER_END);
            t.remove(OVER_BONUS);
        }
    }
}
