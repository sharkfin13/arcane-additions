package com.arcane.additions.spells;

import com.arcane.additions.ArcaneAdditions;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.living.MobEffectEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotResult;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Rules of the Venom Chalice. Equipped: poison never lands on you. Drinking poison gives a timed bonus to attack, attack
 * speed, movement speed (half as much) and spell power. The bonus is the level's base bonus times the poison's strength
 * (+50% per amplifier step). The bonus and its end time are kept in the player's persistent data.
 */
@Mod.EventBusSubscriber(modid = ArcaneAdditions.MODID)
public class VenomChaliceHandler {
    private static final String CONTAINER = "irons_spellbooks:spell_container";
    private static final String KEY_END = "aa_venom_end";
    private static final String KEY_AMOUNT = "aa_venom_amount";
    private static final String SPELL_ID = ArcaneAdditions.MODID + ":venom_chalice";
    /** Base bonus of level 1 to 5 (common to legendary). */
    private static final float[] BASE = {0.10F, 0.15F, 0.20F, 0.30F, 0.40F};
    private static final int MIN_TICKS = 15 * 20;
    private static final int MAX_TICKS = 10 * 60 * 20;
    private static final int MAX_AMPLIFIER = 4;

    private record Mod(Supplier<Attribute> attr, UUID id, String name, float scale) {}

    private static final List<Mod> MODS = List.of(
            new Mod(() -> Attributes.ATTACK_DAMAGE, UUID.fromString("7e3a4b10-5c2d-4f6a-8b11-2d9c0a7e5b01"), "aa_venom_attack", 1.0F),
            new Mod(() -> Attributes.ATTACK_SPEED, UUID.fromString("7e3a4b10-5c2d-4f6a-8b11-2d9c0a7e5b02"), "aa_venom_attack_speed", 1.0F),
            new Mod(() -> Attributes.MOVEMENT_SPEED, UUID.fromString("7e3a4b10-5c2d-4f6a-8b11-2d9c0a7e5b03"), "aa_venom_speed", 0.5F),
            new Mod(AttributeRegistry.SPELL_POWER::get, UUID.fromString("7e3a4b10-5c2d-4f6a-8b11-2d9c0a7e5b04"), "aa_venom_spell_power", 1.0F));

    public static float baseBonus(int level) {
        return BASE[Math.max(0, Math.min(BASE.length - 1, level - 1))];
    }

    // ---- is the spell equipped, and at which level? ---------------------------------------------------------------
    private static int levelIn(ItemStack stack) {
        int best = 0;
        try {
            if (stack == null || stack.isEmpty() || !stack.hasTag()) return 0;
            CompoundTag tag = stack.getTag();
            if (tag == null || !tag.contains(CONTAINER, Tag.TAG_COMPOUND)) return 0;
            ListTag data = tag.getCompound(CONTAINER).getList("data", Tag.TAG_COMPOUND);
            for (int i = 0; i < data.size(); i++) {
                CompoundTag c = data.getCompound(i);
                if (SPELL_ID.equals(c.getString("id"))) best = Math.max(best, Math.max(1, c.getInt("level")));
            }
        } catch (RuntimeException ignored) {
            return 0;
        }
        return best;
    }

    /** The highest level of the Venom Chalice on anything the player has equipped (0 when it is not equipped). */
    public static int equippedLevel(Player p) {
        int best = levelIn(p.getMainHandItem());
        best = Math.max(best, levelIn(p.getOffhandItem()));
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            best = Math.max(best, levelIn(p.getItemBySlot(slot)));
        }
        try {
            List<SlotResult> curios = new ArrayList<>(CuriosApi.getCuriosHelper().findCurios(p, s -> !s.isEmpty()));
            for (SlotResult r : curios) best = Math.max(best, levelIn(r.stack()));
        } catch (Throwable ignored) {
            // Curios missing or changed: only the vanilla slots count
        }
        return best;
    }

    // ---- poison cannot land -----------------------------------------------------------------------------------------
    @SubscribeEvent
    public static void onEffectApplicable(MobEffectEvent.Applicable e) {
        if (e.getEffectInstance().getEffect() != MobEffects.POISON) return;
        if (!(e.getEntity() instanceof ServerPlayer p) || equippedLevel(p) <= 0) return;
        e.setResult(Event.Result.DENY);
    }

    // ---- drinking poison --------------------------------------------------------------------------------------------
    /** The strongest poison among the effects of the item, or null when it has none. */
    private static MobEffectInstance poisonOf(ItemStack stack, Player p) {
        MobEffectInstance best = null;
        List<MobEffectInstance> effects = new ArrayList<>(PotionUtils.getMobEffects(stack));
        FoodProperties food = stack.getFoodProperties(p);
        if (food != null) {
            food.getEffects().forEach(pair -> effects.add(pair.getFirst()));
        }
        for (MobEffectInstance in : effects) {
            if (in.getEffect() != MobEffects.POISON) continue;
            if (best == null || in.getAmplifier() > best.getAmplifier()) best = in;
        }
        return best;
    }

    @SubscribeEvent
    public static void onFinishUsing(LivingEntityUseItemEvent.Finish e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        int level = equippedLevel(p);
        if (level <= 0) return;
        MobEffectInstance poison = poisonOf(e.getItem(), p);
        if (poison == null) return;
        int amp = Math.min(MAX_AMPLIFIER, Math.max(0, poison.getAmplifier()));
        float amount = baseBonus(level) * (1F + 0.5F * amp);
        int ticks = Math.max(MIN_TICKS, Math.min(MAX_TICKS, poison.getDuration()));
        long end = p.level().getGameTime() + ticks;
        CompoundTag t = p.getPersistentData();
        // a new drink replaces the old bonus when it is at least as strong, otherwise it only lengthens it
        if (!active(p) || amount >= t.getFloat(KEY_AMOUNT)) t.putFloat(KEY_AMOUNT, amount);
        t.putLong(KEY_END, Math.max(end, t.getLong(KEY_END)));
        apply(p);
        ServerLevel sl = p.serverLevel();
        sl.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.WITCH_DRINK, SoundSource.PLAYERS, 0.8F, 0.7F);
        sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX(), p.getY() + 1.0, p.getZ(), 25, 0.4, 0.6, 0.4, 0.05);
        report(p);
    }

    // ---- the bonus --------------------------------------------------------------------------------------------------
    private static boolean active(Player p) {
        return p.getPersistentData().getLong(KEY_END) > p.level().getGameTime();
    }

    /** Tells the player which bonus is active (also what casting the spell does). */
    public static void report(ServerPlayer p) {
        if (!active(p)) {
            p.displayClientMessage(Component.translatable("ui.arcane_additions.venom.none"), true);
            return;
        }
        int pct = Math.round(p.getPersistentData().getFloat(KEY_AMOUNT) * 100F);
        long left = (p.getPersistentData().getLong(KEY_END) - p.level().getGameTime()) / 20;
        p.displayClientMessage(Component.translatable("ui.arcane_additions.venom.active", pct, left), true);
    }

    private static void apply(ServerPlayer p) {
        boolean on = active(p);
        float amount = p.getPersistentData().getFloat(KEY_AMOUNT);
        for (Mod m : MODS) {
            try {
                Attribute attr = m.attr().get();
                AttributeInstance ai = attr == null ? null : p.getAttribute(attr);
                if (ai == null) continue;
                AttributeModifier ex = ai.getModifier(m.id());
                double value = amount * m.scale();
                if (!on) {
                    if (ex != null) ai.removeModifier(m.id());
                } else if (ex == null || Math.abs(ex.getAmount() - value) > 1.0E-6) {
                    if (ex != null) ai.removeModifier(m.id());
                    ai.addTransientModifier(new AttributeModifier(m.id(), m.name(), value, AttributeModifier.Operation.MULTIPLY_BASE));
                }
            } catch (Throwable ignored) {
                // an attribute of another mod that is missing or changed: skip it
            }
        }
        if (!on && p.getPersistentData().contains(KEY_END)) {
            p.getPersistentData().remove(KEY_END);
            p.getPersistentData().remove(KEY_AMOUNT);
        }
    }

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        if (p.tickCount % 10 != 0) return;
        apply(p);
        // poison that is already on you (from before the spell was equipped) is cleared too
        if (p.hasEffect(MobEffects.POISON) && equippedLevel(p) > 0) p.removeEffect(MobEffects.POISON);
        if (active(p) && p.tickCount % 40 == 0 && p.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX(), p.getY() + 1.0, p.getZ(), 3, 0.3, 0.6, 0.3, 0.0);
        }
    }
}
