package com.arcane.additions.spells;

import com.arcane.additions.forms.FormState;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.spells.*;
import io.redspace.ironsspellbooks.api.util.Utils;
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
 * Shapeshift: one spell, two forms. Each cast goes one step on: normal -> Golem -> Witch -> normal.
 * Golem: no spells (this one excepted), heavy magic and good physical resistance, strong punch, slow.
 * Witch: much stronger spells, weak punch, more physical damage taken, a little slower.
 */
@AutoSpellConfig
public class ShapeshiftSpell extends AddonSpell {
    public ShapeshiftSpell() {
        super("shapeshift", SpellRarity.EPIC, SchoolRegistry.ELDRITCH_RESOURCE, 5, 20,
                CastType.INSTANT, 0, 40, 10, 1, 0);
    }

    static int durationTicks(int spellLevel) {
        return (30 + 10 * spellLevel) * 20;
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(
                Component.translatable("ui.irons_spellbooks.effect_length", Utils.timeFromTicks(durationTicks(spellLevel), 1)),
                Component.translatable("ui.arcane_additions.shapeshift.cycle"),
                Component.translatable("ui.arcane_additions.golem_form.1"),
                Component.translatable("ui.arcane_additions.golem_form.2"),
                Component.translatable("ui.arcane_additions.golem_form.3"),
                Component.translatable("ui.arcane_additions.witch_form.1"),
                Component.translatable("ui.arcane_additions.witch_form.2"));
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource source, MagicData data) {
        if (caster instanceof ServerPlayer sp) {
            int now = FormState.current(sp);
            int ticks = durationTicks(spellLevel);
            if (now == FormState.NONE) {
                FormState.set(sp, FormState.GOLEM, ticks);
                level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.IRON_GOLEM_REPAIR, SoundSource.PLAYERS, 1.0F, 0.7F);
                burst(level, sp, ParticleTypes.POOF);
            } else if (now == FormState.GOLEM) {
                FormState.set(sp, FormState.WITCH, ticks);
                level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.WITCH_DRINK, SoundSource.PLAYERS, 1.0F, 0.8F);
                burst(level, sp, ParticleTypes.WITCH);
            } else {
                FormState.clear(sp);
                level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.6F, 1.2F);
                burst(level, sp, ParticleTypes.POOF);
            }
        }
        super.onCast(level, spellLevel, caster, source, data);
    }

    private static void burst(Level level, ServerPlayer sp, net.minecraft.core.particles.SimpleParticleType type) {
        if (level instanceof ServerLevel sl) {
            sl.sendParticles(type, sp.getX(), sp.getY() + 1, sp.getZ(), 35, 0.5, 0.8, 0.5, 0.08);
        }
    }
}
