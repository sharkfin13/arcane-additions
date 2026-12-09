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
    // Soul Chain
    public static final String CHAIN_END = "aa_chain_end";
    public static final String CHAIN_GROUP = "aa_chain_group";
    public static final String CHAIN_SHARE = "aa_chain_share";
    // Echo Mark
    public static final String ECHO_END = "aa_echo_end";
    public static final String ECHO_SUM = "aa_echo_sum";
    public static final String ECHO_RATIO = "aa_echo_ratio";
    public static final String ECHO_BY = "aa_echo_by";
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
    // Mana Loan
    public static final String LOAN_DUE = "aa_loan_due";
    public static final String LOAN_OWED = "aa_loan_owed";
    public static final String LOAN_LENDER = "aa_loan_lender";
    // Bond Guard
    public static final String BOND_END = "aa_bond_end";
    public static final String BOND_RATIO = "aa_bond_ratio";
    public static final String BOND_GUARDIAN = "aa_bond_guardian";
    // Grudge
    public static final String GRUDGE_END = "aa_grudge_end";
    public static final String GRUDGE_BONUS = "aa_grudge_bonus";
    public static final String MARK_END = "aa_mark_end";
    public static final String MARK_BY = "aa_mark_by";
    public static final String MARK_BONUS = "aa_mark_bonus";
    // Price of Silence
    public static final String SILENCE_END = "aa_silence_end";
    public static final String SILENCE_BONUS = "aa_silence_bonus";
    public static final String BOOST_END = "aa_boost_end";
    public static final String BOOST_BONUS = "aa_boost_bonus";
    // Delayed Bomb
    public static final String BOMB_END = "aa_bomb_end";
    public static final String BOMB_ARM = "aa_bomb_arm";
    public static final String BOMB_BY = "aa_bomb_by";
    public static final String BOMB_DAMAGE = "aa_bomb_damage";
    public static final String BOMB_X = "aa_bomb_x";
    public static final String BOMB_Z = "aa_bomb_z";
    public static final String BOMB_STILL = "aa_bomb_still";
    /** Explosion radius of the Delayed Bomb, in blocks. */
    public static final int BOMB_RADIUS = 7;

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
        Entity src = e.getSource().getEntity();

        // Grudge: whoever hurts the caster gets marked.
        if (t.getLong(GRUDGE_END) > now && src instanceof LivingEntity atk && atk != victim) {
            CompoundTag at = atk.getPersistentData();
            at.putString(MARK_BY, victim.getUUID().toString());
            at.putLong(MARK_END, now + 200);
            at.putFloat(MARK_BONUS, t.getFloat(GRUDGE_BONUS));
            if (victim.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.ANGRY_VILLAGER, atk.getX(), atk.getY() + atk.getBbHeight() + 0.3, atk.getZ(), 4, 0.2, 0.1, 0.2, 0.0);
            }
        }
        // Grudge: the caster deals extra damage to a marked victim.
        if (src != null && t.getLong(MARK_END) > now && src.getUUID().toString().equals(t.getString(MARK_BY))) {
            e.setAmount(e.getAmount() * (1f + t.getFloat(MARK_BONUS)));
        }

        // Borrowed Time: the damage is stored instead of taken.
        if (t.getLong(DEBT_END) > now) {
            t.putFloat(DEBT_SUM, t.getFloat(DEBT_SUM) + e.getAmount());
            e.setCanceled(true);
            return;
        }

        // Bond Guard: a share of the damage is taken by the guardian instead.
        if (t.getLong(BOND_END) > now && victim.level() instanceof ServerLevel bsl) {
            try {
                Player guardian = bsl.getPlayerByUUID(UUID.fromString(t.getString(BOND_GUARDIAN)));
                if (guardian != null && guardian != victim && guardian.isAlive() && guardian.distanceToSqr(victim) <= 32 * 32) {
                    float moved = e.getAmount() * t.getFloat(BOND_RATIO);
                    e.setAmount(e.getAmount() - moved);
                    busy = true;
                    try {
                        guardian.invulnerableTime = 0;
                        guardian.hurt(e.getSource(), moved);
                    } finally {
                        busy = false;
                    }
                    bsl.sendParticles(ParticleTypes.HEART, guardian.getX(), guardian.getY() + 1.5, guardian.getZ(), 2, 0.2, 0.2, 0.2, 0.0);
                }
            } catch (IllegalArgumentException ignored) {
            }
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
        long now = v.level().getGameTime();

        // Echo Mark: replay the recorded damage.
        if (t.contains(ECHO_END) && now >= t.getLong(ECHO_END)) {
            float amount = t.getFloat(ECHO_SUM) * t.getFloat(ECHO_RATIO);
            String by = t.getString(ECHO_BY);
            t.remove(ECHO_END);
            t.remove(ECHO_SUM);
            t.remove(ECHO_RATIO);
            t.remove(ECHO_BY);
            if (amount > 0 && v.isAlive()) {
                Player caster = findPlayer(v, by);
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

        // Mana Loan: the borrower repays the lender with interest, or runs dry.
        if (t.contains(LOAN_DUE) && now >= t.getLong(LOAN_DUE) && v instanceof ServerPlayer borrower) {
            float owed = t.getFloat(LOAN_OWED);
            String lenderId = t.getString(LOAN_LENDER);
            t.remove(LOAN_DUE);
            t.remove(LOAN_OWED);
            t.remove(LOAN_LENDER);
            MagicData bm = MagicData.getPlayerMagicData(borrower);
            float have = bm.getMana();
            float pay = Math.min(have, owed);
            bm.setMana(have - pay);
            syncMana(borrower);
            Player lender = findPlayer(borrower, lenderId);
            if (lender instanceof ServerPlayer lsp) {
                MagicData lm = MagicData.getPlayerMagicData(lsp);
                float max = (float) lsp.getAttributeValue(AttributeRegistry.MAX_MANA.get());
                lm.setMana(Math.min(max, lm.getMana() + pay));
                syncMana(lsp);
            }
            if (pay < owed) {
                borrower.displayClientMessage(Component.translatable("ui.arcane_additions.loan_default"), true);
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

        // Delayed Bomb: explodes when the victim stands still.
        if (t.contains(BOMB_END)) {
            if (now >= t.getLong(BOMB_END) || !v.isAlive()) {
                clearBomb(t);
            } else {
                // Fuse sparks over the victim's head while the bomb is planted.
                if (now % 4 == 0 && v.level() instanceof ServerLevel fsl) {
                    fsl.sendParticles(ParticleTypes.LARGE_SMOKE, v.getX(), v.getY() + v.getBbHeight() + 0.4, v.getZ(), 2, 0.15, 0.1, 0.15, 0.01);
                    fsl.sendParticles(ParticleTypes.FLAME, v.getX(), v.getY() + v.getBbHeight() + 0.5, v.getZ(), 3, 0.15, 0.1, 0.15, 0.02);
                    fsl.sendParticles(ParticleTypes.LAVA, v.getX(), v.getY() + v.getBbHeight() + 0.3, v.getZ(), 1, 0.2, 0.1, 0.2, 0.0);
                }
                double dx = v.getX() - t.getDouble(BOMB_X);
                double dz = v.getZ() - t.getDouble(BOMB_Z);
                t.putDouble(BOMB_X, v.getX());
                t.putDouble(BOMB_Z, v.getZ());
                if (dx * dx + dz * dz > 0.0004 || !v.onGround()) {
                    t.putInt(BOMB_STILL, 0);
                } else {
                    int still = t.getInt(BOMB_STILL) + 1;
                    t.putInt(BOMB_STILL, still);
                    if (still >= 10 && now >= t.getLong(BOMB_ARM)) {
                        detonate(v, t);
                    }
                }
            }
        }
    }

    private static void clearBomb(CompoundTag t) {
        t.remove(BOMB_END);
        t.remove(BOMB_ARM);
        t.remove(BOMB_BY);
        t.remove(BOMB_DAMAGE);
        t.remove(BOMB_X);
        t.remove(BOMB_Z);
        t.remove(BOMB_STILL);
    }

    private static void detonate(LivingEntity v, CompoundTag t) {
        float damage = t.getFloat(BOMB_DAMAGE);
        Player caster = findPlayer(v, t.getString(BOMB_BY));
        clearBomb(t);
        double radius = BOMB_RADIUS;
        List<LivingEntity> victims = v.level().getEntitiesOfClass(LivingEntity.class, v.getBoundingBox().inflate(radius));
        busy = true;
        try {
            for (LivingEntity o : victims) {
                if (o == caster || o.distanceToSqr(v) > radius * radius) continue;
                o.invulnerableTime = 0;
                if (caster != null) {
                    DamageSources.applyDamage(o, damage, AddonSpells.DELAYED_BOMB.get().getDamageSource(caster));
                } else {
                    o.hurt(o.damageSources().magic(), damage);
                }
                // Blast knockback away from the centre.
                Vec3 away = o.position().subtract(v.position());
                Vec3 flat = new Vec3(away.x, 0, away.z);
                if (flat.lengthSqr() > 0.0001) {
                    flat = flat.normalize();
                    o.push(flat.x * 1.3, 0.7, flat.z * 1.3);
                } else {
                    o.push(0, 0.9, 0);
                }
                o.hurtMarked = true;
            }
        } finally {
            busy = false;
        }
        if (v.level() instanceof ServerLevel sl) {
            bombEffects(sl, v.getX(), v.getY() + 0.5, v.getZ(), radius);
        }
    }

    /** The big, flashy explosion visuals and sounds of the Delayed Bomb. */
    private static void bombEffects(ServerLevel sl, double x, double y, double z, double radius) {
        // Core: huge explosion emitters, a blinding flash and a fireball.
        sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, x, y + 0.5, z, 3, radius * 0.25, 0.3, radius * 0.25, 0.0);
        sl.sendParticles(ParticleTypes.FLASH, x, y + 1.0, z, 3, 0.5, 0.5, 0.5, 0.0);
        sl.sendParticles(ParticleTypes.EXPLOSION, x, y + 0.5, z, 40, radius * 0.5, 0.8, radius * 0.5, 0.0);
        sl.sendParticles(ParticleTypes.FLAME, x, y + 1.0, z, 300, radius * 0.4, 1.2, radius * 0.4, 0.25);
        sl.sendParticles(ParticleTypes.LAVA, x, y + 1.0, z, 80, radius * 0.4, 0.8, radius * 0.4, 0.0);
        sl.sendParticles(ParticleTypes.LARGE_SMOKE, x, y + 1.5, z, 120, radius * 0.4, 1.5, radius * 0.4, 0.08);
        sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, x, y + 1.0, z, 25, radius * 0.3, 0.5, radius * 0.3, 0.12);
        sl.sendParticles(ParticleTypes.FIREWORK, x, y + 2.0, z, 150, radius * 0.5, 1.5, radius * 0.5, 0.35);
        // Shockwave rings on the ground at several radii.
        for (int ring = 1; ring <= 4; ring++) {
            double r = radius * ring / 4.0;
            int points = 16 + ring * 14;
            for (int i = 0; i < points; i++) {
                double a = (Math.PI * 2 * i) / points;
                double px = x + Math.cos(a) * r;
                double pz = z + Math.sin(a) * r;
                sl.sendParticles(ParticleTypes.FLAME, px, y, pz, 1, 0.0, 0.05, 0.0, 0.04);
                if (ring >= 3) {
                    sl.sendParticles(ParticleTypes.SMOKE, px, y + 0.2, pz, 1, 0.1, 0.1, 0.1, 0.02);
                }
            }
        }
        // A pillar of fire rising from the centre.
        for (int h = 0; h < 14; h++) {
            sl.sendParticles(ParticleTypes.FLAME, x, y + h * 0.5, z, 6, 0.3, 0.1, 0.3, 0.05);
            sl.sendParticles(ParticleTypes.LAVA, x, y + h * 0.5, z, 1, 0.3, 0.1, 0.3, 0.0);
        }
        // Layered sounds.
        sl.playSound(null, x, y, z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 4.0f, 0.6f);
        sl.playSound(null, x, y, z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 3.0f, 1.0f);
        sl.playSound(null, x, y, z, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 3.0f, 0.7f);
        sl.playSound(null, x, y, z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 2.0f, 1.2f);
    }

    private static Player findPlayer(Entity near, String uuid) {
        if (uuid == null || uuid.isEmpty()) return null;
        try {
            return near.level().getPlayerByUUID(UUID.fromString(uuid));
        } catch (IllegalArgumentException ex) {
            return null;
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
