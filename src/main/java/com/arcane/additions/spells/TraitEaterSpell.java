package com.arcane.additions.spells;

import com.arcane.additions.TraitHandler;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.spells.AutoSpellConfig;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.CastType;
import io.redspace.ironsspellbooks.api.spells.SpellRarity;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.capabilities.magic.TargetEntityCastData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Trait Eater: eats a trait of the target for a while. From another player it takes one of their traits (it is sealed
 * on them for the same time and you have it instead). From a mob it is a freshly rolled random trait, good side and
 * bad side together. Several can be had at once (see TraitHandler.eat).
 */
@AutoSpellConfig
public class TraitEaterSpell extends AddonSpell {
    public TraitEaterSpell() {
        super("trait_eater", SpellRarity.EPIC, SchoolRegistry.BLOOD_RESOURCE, 5, 90,
                CastType.LONG, 20, 80, 15, 1, 0);
    }

    public static int durationTicks(int spellLevel) {
        return (30 + 15 * spellLevel) * 20;
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(
                Component.translatable("ui.irons_spellbooks.effect_length", Utils.timeFromTicks(durationTicks(spellLevel), 1)),
                Component.translatable("ui.arcane_additions.eater.effect"));
    }

    @Override
    public boolean checkPreCastConditions(Level level, int spellLevel, LivingEntity entity, MagicData data) {
        return Utils.preCastTargetHelper(level, entity, data, this, 20, .35f);
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource source, MagicData data) {
        if (caster instanceof ServerPlayer sp && level instanceof ServerLevel sl
                && data.getAdditionalCastData() instanceof TargetEntityCastData td) {
            LivingEntity target = td.getTarget(sl);
            if (target != null) {
                String what = TraitHandler.eat(sp, target, durationTicks(spellLevel));
                if (what != null) {
                    sl.sendParticles(ParticleTypes.SOUL, target.getX(), target.getY() + target.getBbHeight() * 0.6, target.getZ(), 25, 0.3, 0.4, 0.3, 0.05);
                    sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, sp.getX(), sp.getY() + 1.0, sp.getZ(), 20, 0.3, 0.5, 0.3, 0.05);
                    sl.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.GENERIC_EAT, SoundSource.PLAYERS, 1.0F, 0.5F);
                    sp.sendSystemMessage(Component.translatable("ui.arcane_additions.eater.got", durationTicks(spellLevel) / 20, what)
                            .withStyle(ChatFormatting.DARK_RED));
                } else {
                    sp.displayClientMessage(Component.translatable("ui.arcane_additions.eater.none").withStyle(ChatFormatting.GRAY), true);
                }
            }
        }
        super.onCast(level, spellLevel, caster, source, data);
    }
}
