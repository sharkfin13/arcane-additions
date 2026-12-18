package com.arcane.additions.spells;

import com.arcane.additions.ArcaneAdditions;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Time Stop. For a few seconds everything around the caster except the caster stands still: living things stop
 * (no AI, no gravity, no movement) and so do arrows and other projectiles that are not the caster's own. A frozen
 * thing cannot be hurt. The damage it would have taken is kept instead, and when time starts again every frozen
 * thing takes what it was owed in one blow (dealt in the caster's name). Other players cannot move, hit, place or break blocks
 * or use items while frozen. Stops are kept in memory only: if the server shuts down the freeze flags saved on entities are removed
 * again when those entities join the world.
 */
@Mod.EventBusSubscriber(modid = ArcaneAdditions.MODID)
public class TimeStopHandler {
    private static final String KEY = "aa_timestop";
    private static final float DEBT_CAP = 2048F;
    private static final Map<UUID, Stop> STOPS = new HashMap<>();

    private static final class Stop {
        final ServerLevel level;
        long end;
        int radius;
        final Set<UUID> frozen = new HashSet<>();
        final Map<UUID, Float> debt = new HashMap<>();

        Stop(ServerLevel level, long end, int radius) {
            this.level = level;
            this.end = end;
            this.radius = radius;
        }
    }

    /** Starts (or renews) the stop of this caster. */
    public static void start(LivingEntity caster, int ticks, int radius) {
        if (!(caster.level() instanceof ServerLevel sl)) return;
        UUID id = caster.getUUID();
        long end = sl.getGameTime() + ticks;
        Stop s = STOPS.get(id);
        if (s != null && s.level == sl) {
            s.end = end;
            s.radius = radius;
        } else {
            if (s != null) {
                STOPS.remove(id);
                finish(s, caster);
            }
            s = new Stop(sl, end, radius);
            STOPS.put(id, s);
        }
        sl.playSound(null, caster.getX(), caster.getY(), caster.getZ(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1.2F, 0.5F);
        ring(sl, caster, radius);
        sweep(caster, s);
    }

    public static boolean isActive(LivingEntity caster) {
        return STOPS.containsKey(caster.getUUID());
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || STOPS.isEmpty()) return;
        for (Iterator<Map.Entry<UUID, Stop>> it = STOPS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Stop> en = it.next();
            Stop s = en.getValue();
            Entity c = s.level.getEntity(en.getKey());
            long now = s.level.getGameTime();
            if (!(c instanceof LivingEntity caster) || !caster.isAlive() || now >= s.end) {
                it.remove();
                finish(s, c instanceof LivingEntity l && l.isAlive() ? l : null);
                continue;
            }
            if (now % 2 == 0) sweep(caster, s);
            hold(s, now);
            if (now % 20 == 0 && caster instanceof ServerPlayer sp) {
                long left = (s.end - now + 19) / 20;
                sp.displayClientMessage(Component.translatable("ui.arcane_additions.timestop.inside", left)
                        .withStyle(ChatFormatting.AQUA), true);
            }
        }
    }

    /** Freezes everything newly inside the radius. */
    private static void sweep(LivingEntity caster, Stop s) {
        AABB box = caster.getBoundingBox().inflate(s.radius);
        double r2 = (double) s.radius * s.radius;
        List<Entity> list = s.level.getEntitiesOfClass(Entity.class, box, en -> en != caster && en.isAlive()
                && !s.frozen.contains(en.getUUID()) && !en.getPersistentData().contains(KEY, 10)
                && freezable(en, caster) && en.distanceToSqr(caster) <= r2);
        for (Entity en : list) freeze(en, s);
    }

    private static boolean freezable(Entity en, LivingEntity caster) {
        if (en instanceof ArmorStand) return false;
        if (en instanceof Player p && p.isSpectator()) return false;
        if (en instanceof LivingEntity) return true;
        return en instanceof Projectile p && p.getOwner() != caster;
    }

    private static void freeze(Entity en, Stop s) {
        CompoundTag t = new CompoundTag();
        t.putBoolean("ai", en instanceof Mob m && m.isNoAi());
        t.putBoolean("ng", en.isNoGravity());
        if (en instanceof Projectile) {
            Vec3 v = en.getDeltaMovement();
            t.putDouble("vx", v.x);
            t.putDouble("vy", v.y);
            t.putDouble("vz", v.z);
        }
        en.getPersistentData().put(KEY, t);
        if (en instanceof Mob m) m.setNoAi(true);
        en.setNoGravity(true);
        en.setDeltaMovement(Vec3.ZERO);
        en.hurtMarked = true;
        s.frozen.add(en.getUUID());
        s.level.sendParticles(ParticleTypes.END_ROD, en.getX(), en.getY() + en.getBbHeight() * 0.5, en.getZ(), 6, 0.2, 0.3, 0.2, 0.02);
    }

    /** Keeps everything frozen in place. */
    private static void hold(Stop s, long now) {
        for (Iterator<UUID> it = s.frozen.iterator(); it.hasNext(); ) {
            Entity en = s.level.getEntity(it.next());
            if (en == null || !en.isAlive()) {
                it.remove();
                continue;
            }
            en.setDeltaMovement(Vec3.ZERO);
            if (en instanceof Player p && now % 10 == 0) {
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 10, false, false, false));
                p.addEffect(new MobEffectInstance(MobEffects.JUMP, 30, 128, false, false, false));
            }
            if (now % 10 == 0) {
                s.level.sendParticles(ParticleTypes.ASH, en.getX(), en.getY() + en.getBbHeight() * 0.6, en.getZ(), 1, 0.2, 0.3, 0.2, 0.0);
            }
        }
    }

    /** Time starts again: release everything, then everything takes the damage it was owed in one blow. */
    private static void finish(Stop s, LivingEntity caster) {
        for (UUID id : s.frozen) {
            Entity en = s.level.getEntity(id);
            if (en != null) unfreeze(en);
        }
        DamageSource src = caster != null ? s.level.damageSources().indirectMagic(caster, caster) : s.level.damageSources().magic();
        for (Map.Entry<UUID, Float> d : s.debt.entrySet()) {
            Entity en = s.level.getEntity(d.getKey());
            if (en instanceof LivingEntity le && le.isAlive()) {
                le.invulnerableTime = 0;
                le.hurt(src, Math.min(d.getValue(), DEBT_CAP));
                s.level.sendParticles(ParticleTypes.CRIT, le.getX(), le.getY() + le.getBbHeight() * 0.5, le.getZ(), 20, 0.3, 0.4, 0.3, 0.3);
            }
        }
        s.frozen.clear();
        s.debt.clear();
        if (caster != null) {
            s.level.playSound(null, caster.getX(), caster.getY(), caster.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.2F, 1.5F);
            ring(s.level, caster, s.radius);
            if (caster instanceof ServerPlayer sp) {
                sp.displayClientMessage(Component.translatable("ui.arcane_additions.timestop.ended").withStyle(ChatFormatting.AQUA), true);
            }
        }
    }

    private static void unfreeze(Entity en) {
        CompoundTag data = en.getPersistentData();
        if (!data.contains(KEY, 10)) return;
        CompoundTag t = data.getCompound(KEY);
        data.remove(KEY);
        if (en instanceof Mob m) m.setNoAi(t.getBoolean("ai"));
        en.setNoGravity(t.getBoolean("ng"));
        if (t.contains("vx")) {
            en.setDeltaMovement(t.getDouble("vx"), t.getDouble("vy"), t.getDouble("vz"));
            en.hurtMarked = true;
        }
        if (en instanceof Player p) {
            MobEffectInstance slow = p.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
            if (slow != null && slow.getAmplifier() == 10) p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
            MobEffectInstance jump = p.getEffect(MobEffects.JUMP);
            if (jump != null && jump.getAmplifier() == 128) p.removeEffect(MobEffects.JUMP);
        }
    }

    private static void ring(ServerLevel level, LivingEntity caster, int radius) {
        double r = Math.min(radius, 12);
        for (int i = 0; i < 48; i++) {
            double a = i / 48.0 * Math.PI * 2;
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, caster.getX() + Math.cos(a) * r, caster.getY() + 0.3,
                    caster.getZ() + Math.sin(a) * r, 1, 0.0, 0.2, 0.0, 0.02);
        }
    }

    /** A frozen thing cannot be hurt (the damage is kept for later) and cannot hurt anyone. */
    @SubscribeEvent
    public static void onAttack(LivingAttackEvent e) {
        if (STOPS.isEmpty()) return;
        LivingEntity target = e.getEntity();
        if (target.level().isClientSide) return;
        Entity attacker = e.getSource().getEntity();
        if (attacker != null) {
            for (Stop s : STOPS.values()) {
                if (s.frozen.contains(attacker.getUUID())) {
                    e.setCanceled(true);
                    return;
                }
            }
        }
        if (e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return; // the void and /kill are not stopped
        UUID id = target.getUUID();
        for (Stop s : STOPS.values()) {
            if (s.frozen.contains(id)) {
                e.setCanceled(true);
                s.debt.merge(id, e.getAmount(), Float::sum);
                s.level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY() + target.getBbHeight() * 0.5, target.getZ(), 3, 0.2, 0.3, 0.2, 0.1);
                return;
            }
        }
    }

    private static boolean isFrozen(Entity en) {
        if (en == null || en.level().isClientSide || STOPS.isEmpty()) return false;
        for (Stop s : STOPS.values()) {
            if (s.frozen.contains(en.getUUID())) return true;
        }
        return false;
    }

    // A frozen player can neither place or break blocks nor use or throw items nor cast (spells start from using an item).
    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent e) {
        if (isFrozen(e.getPlayer())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent e) {
        if (isFrozen(e.getEntity())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem e) {
        if (isFrozen(e.getEntity())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock e) {
        if (isFrozen(e.getEntity())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock e) {
        if (isFrozen(e.getEntity())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract e) {
        if (isFrozen(e.getEntity())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onUseStart(LivingEntityUseItemEvent.Start e) {
        if (isFrozen(e.getEntity())) e.setCanceled(true);
    }

    /** Cleans up freeze flags that were saved with an entity while a stop that no longer exists was running. */
    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent e) {
        Entity en = e.getEntity();
        if (en.level().isClientSide || !en.getPersistentData().contains(KEY, 10)) return;
        for (Stop s : STOPS.values()) {
            if (s.frozen.contains(en.getUUID())) return;
        }
        unfreeze(en);
    }
}
