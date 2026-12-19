package com.arcane.additions.spells;

import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.spells.AutoSpellConfig;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.CastType;
import io.redspace.ironsspellbooks.api.spells.SpellRarity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Replicate: makes one copy of the item in your main hand (see DuplicateHandler for what can be copied).
 * The price is 1000 mana and a debuff that lasts 60 seconds and survives death.
 */
@AutoSpellConfig
public class ReplicateSpell extends AddonSpell {
    public ReplicateSpell() {
        super("replicate", SpellRarity.LEGENDARY, SchoolRegistry.ENDER_RESOURCE, 1, 120,
                CastType.INSTANT, 0, 1000, 0, 1, 0);
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(
                Component.translatable("ui.arcane_additions.replicate.effect"),
                Component.translatable("ui.arcane_additions.replicate.price"));
    }

    @Override
    public boolean checkPreCastConditions(Level level, int spellLevel, LivingEntity entity, MagicData data) {
        if (level.isClientSide || !(entity instanceof ServerPlayer sp)) return true;
        String why = DuplicateHandler.refusal(sp.getMainHandItem());
        if (why == null) return true;
        sp.displayClientMessage(Component.translatable("ui.arcane_additions.replicate.no_" + why).withStyle(ChatFormatting.RED), true);
        return false;
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource source, MagicData data) {
        if (caster instanceof ServerPlayer sp && level instanceof ServerLevel sl) {
            ItemStack held = sp.getMainHandItem();
            if (DuplicateHandler.refusal(held) == null) {
                ItemStack copy = DuplicateHandler.copyOf(held);
                if (!sp.getInventory().add(copy)) {
                    sp.drop(copy, false);
                }
                DuplicateHandler.start(sp);
                sl.sendParticles(ParticleTypes.PORTAL, sp.getX(), sp.getY() + 1.0, sp.getZ(), 60, 0.5, 0.6, 0.5, 0.8);
                sl.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 0.6F);
                sp.sendSystemMessage(Component.translatable("ui.arcane_additions.replicate.done").withStyle(ChatFormatting.LIGHT_PURPLE));
            }
        }
        super.onCast(level, spellLevel, caster, source, data);
    }
}
