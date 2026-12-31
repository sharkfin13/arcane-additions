package com.arcane.additions.spells;

import com.arcane.additions.ArcaneAdditions;
import com.arcane.additions.SpellNbt;
import com.arcane.additions.forms.FormNet;
import com.arcane.additions.mobs.BossMob;
import io.redspace.ironsspellbooks.api.events.SpellPreCastEvent;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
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
import net.minecraftforge.event.RegisterCommandsEvent;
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
    /** Kept through death: the player has switched the automatic start off. */
    private static final String OFF_KEY = "aa_feign_off";
    private static final String TOGGLE_TIME_KEY = "aa_feign_toggled";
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

    // ---- on / off switch for the automatic start ------------------------------------------------------------------
    public static boolean autoEnabled(Player p) {
        return !p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getBoolean(OFF_KEY);
    }

    private static void setAuto(ServerPlayer p, boolean on) {
        CompoundTag kept = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        kept.putBoolean(OFF_KEY, !on);
        p.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);
        tellState(p);
    }

    private static void tellState(ServerPlayer p) {
        boolean on = autoEnabled(p);
        p.displayClientMessage(Component.literal("死んだフリの自動発動: " + (on ? "オン" : "オフ"))
                .withStyle(on ? ChatFormatting.GREEN : ChatFormatting.RED), false);
    }

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("playdead")
                .executes(c -> {
                    tellState(c.getSource().getPlayerOrException());
                    return 1;
                })
                .then(Commands.literal("on").executes(c -> {
                    setAuto(c.getSource().getPlayerOrException(), true);
                    return 1;
                }))
                .then(Commands.literal("off").executes(c -> {
                    setAuto(c.getSource().getPlayerOrException(), false);
                    return 1;
                })));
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
        if (!autoEnabled(p) || !equipped(p)) return;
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
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        if (feigning(p)) {
            e.setCanceled(true);
        } else if (p.isShiftKeyDown() && e.getSpellId().equals(AddonSpells.PLAY_DEAD.get().getSpellId())) {
            // sneaking + casting it flips the switch instead of casting: no mana, no cooldown
            e.setCanceled(true);
            long now = p.level().getGameTime();
            if (now - p.getPersistentData().getLong(TOGGLE_TIME_KEY) < 10) return;
            p.getPersistentData().putLong(TOGGLE_TIME_KEY, now);
            setAuto(p, !autoEnabled(p));
        }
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
