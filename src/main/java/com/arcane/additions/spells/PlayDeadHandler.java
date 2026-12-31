package com.arcane.additions.spells;

import com.arcane.additions.ArcaneAdditions;
import com.arcane.additions.SpellNbt;
import com.arcane.additions.forms.FormNet;
import com.arcane.additions.mobs.BossMob;
import io.redspace.ironsspellbooks.api.events.SpellPreCastEvent;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotResult;

import java.util.ArrayList;
import java.util.List;

/** State and rules of Play Dead. The state lives in the player's persistent data (the game time it began). */
@Mod.EventBusSubscriber(modid = ArcaneAdditions.MODID)
public class PlayDeadHandler {
    /** Sent to the clients through the forms channel: the player lies on the ground. */
    public static final int CODE = 3;
    private static final String KEY = "aa_feign";
    private static final float COST = 200F;
    private static final int MIN_TICKS = 20;
    private static final float MANA_PER_SECOND = 25F;
    private static final float HEALTH_PER_SECOND = 2F;

    public static boolean feigning(Player p) {
        return p.getPersistentData().contains(KEY, 4);
    }

    public static void start(ServerPlayer p, boolean charge) {
        if (feigning(p)) return;
        if (charge) {
            MagicData md = MagicData.getPlayerMagicData(p);
            md.setMana(Math.max(0F, md.getMana() - COST));
        }
        p.getPersistentData().putLong(KEY, p.level().getGameTime());
        p.stopUsingItem();
        p.setSprinting(false);
        applyEffects(p);
        FormNet.broadcast(p, CODE);
        ServerLevel level = p.serverLevel();
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_DEATH, SoundSource.PLAYERS, 1.0F, 1.0F);
        level.sendParticles(ParticleTypes.SMOKE, p.getX(), p.getY() + 0.5, p.getZ(), 30, 0.4, 0.3, 0.4, 0.02);
        p.displayClientMessage(Component.translatable("ui.arcane_additions.play_dead.hint"), true);
    }

    public static void revive(ServerPlayer p) {
        if (!feigning(p)) return;
        p.getPersistentData().remove(KEY);
        p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        FormNet.broadcast(p, 0);
        ServerLevel level = p.serverLevel();
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.6F, 1.4F);
        level.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1.0, p.getZ(), 25, 0.4, 0.6, 0.4, 0.08);
        p.displayClientMessage(Component.translatable("ui.arcane_additions.play_dead.revived"), true);
    }

    private static void applyEffects(ServerPlayer p) {
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 6, false, false, false));
    }

    // ---- is the spell equipped? ---------------------------------------------------------------------------------
    private static boolean has(ItemStack stack) {
        if (stack.isEmpty()) return false;
        for (AbstractSpell spell : SpellNbt.spellsOf(stack)) {
            if (spell instanceof PlayDeadSpell) return true;
        }
        return false;
    }

    private static boolean equipped(ServerPlayer p) {
        try {
            if (has(p.getMainHandItem()) || has(p.getOffhandItem())) return true;
            for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                if (has(p.getItemBySlot(slot))) return true;
            }
            List<SlotResult> curios = new ArrayList<>(CuriosApi.getCuriosHelper().findCurios(p, s -> !s.isEmpty()));
            for (SlotResult r : curios) {
                if (has(r.stack())) return true;
            }
        } catch (Throwable t) {
            return false;
        }
        return false;
    }

    // ---- automatic start ---------------------------------------------------------------------------------------
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onDeath(LivingDeathEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        // the big bosses are not fooled: their hit kills, and it does not start the act either
        boolean cannotBeSaved = e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                || e.getSource().getEntity() instanceof BossMob;
        if (feigning(p)) {
            if (cannotBeSaved) { // the void, /kill and the bosses still end it
                p.getPersistentData().remove(KEY);
                FormNet.broadcast(p, 0);
            } else {
                e.setCanceled(true);
                p.setHealth(1F);
            }
            return;
        }
        if (cannotBeSaved) return;
        if (MagicData.getPlayerMagicData(p).getMana() < COST) return;
        if (!equipped(p)) return;
        e.setCanceled(true);
        p.setHealth(1F);
        start(p, true);
    }

    // ---- while it lasts -----------------------------------------------------------------------------------------
    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || !feigning(p)) return;
        long age = p.level().getGameTime() - p.getPersistentData().getLong(KEY);
        if (p.isShiftKeyDown() && age >= MIN_TICKS) {
            revive(p);
            return;
        }
        p.setSprinting(false);
        if (p.tickCount % 10 == 0) applyEffects(p);
        if (p.tickCount % 20 == 0) {
            if (p.getFoodData().getFoodLevel() > 0) {
                p.getFoodData().setFoodLevel(p.getFoodData().getFoodLevel() - 1);
                p.setHealth(Math.min(p.getMaxHealth(), p.getHealth() + HEALTH_PER_SECOND));
                MagicData md = MagicData.getPlayerMagicData(p);
                float max = (float) p.getAttributeValue(AttributeRegistry.MAX_MANA.get());
                md.setMana(Math.min(max, md.getMana() + MANA_PER_SECOND));
            }
            FormNet.broadcast(p, CODE);
        }
        if (p.tickCount % 60 == 0) {
            p.displayClientMessage(Component.translatable("ui.arcane_additions.play_dead.hint"), true);
        }
    }

    @SubscribeEvent
    public static void onJump(LivingEvent.LivingJumpEvent e) {
        if (e.getEntity() instanceof Player p && feigning(p)) {
            p.setDeltaMovement(p.getDeltaMovement().multiply(1, 0, 1));
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onAttacked(LivingAttackEvent e) {
        if (e.getEntity() instanceof Player p && feigning(p) && !e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                && !(e.getSource().getEntity() instanceof BossMob)) {
            e.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onTarget(LivingChangeTargetEvent e) {
        if (e.getNewTarget() instanceof Player p && feigning(p) && !(e.getEntity() instanceof BossMob)) e.setNewTarget(null);
    }

    @SubscribeEvent
    public static void onPreCast(SpellPreCastEvent e) {
        if (!e.getEntity().level().isClientSide && feigning(e.getEntity())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onAttackEntity(AttackEntityEvent e) {
        if (feigning(e.getEntity())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onUseItem(PlayerInteractEvent.RightClickItem e) {
        if (feigning(e.getEntity())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onUseBlock(PlayerInteractEvent.RightClickBlock e) {
        if (feigning(e.getEntity())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onBreak(PlayerInteractEvent.LeftClickBlock e) {
        if (feigning(e.getEntity())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onInteractEntity(PlayerInteractEvent.EntityInteract e) {
        if (feigning(e.getEntity())) e.setCanceled(true);
    }

    // ---- keeping the clients in sync ---------------------------------------------------------------------------
    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking e) {
        if (e.getTarget() instanceof ServerPlayer target && e.getEntity() instanceof ServerPlayer viewer && feigning(target)) {
            FormNet.sendTo(viewer, target.getUUID(), CODE);
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && feigning(p)) FormNet.broadcast(p, CODE);
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) p.getPersistentData().remove(KEY);
    }
}
