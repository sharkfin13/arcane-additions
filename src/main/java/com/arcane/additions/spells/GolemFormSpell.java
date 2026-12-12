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
 * Golem Form: turn into a mossy stone golem. No spells while it lasts, but heavy resistance to magic and a good deal
 * to physical damage, a strong punch, and you are slow. Casting it again (the only spell the golem can cast) ends the form.
 */
@AutoSpellConfig
public class GolemFormSpell extends AddonSpell {
    public GolemFormSpell() {
        super("golem_form", SpellRarity.EPIC, SchoolRegistry.NATURE_RESOURCE, 5, 40,
                CastType.INSTANT, 0, 40, 10, 1, 0);
    }

    static int durationTicks(int spellLevel) {
        return (30 + 10 * spellLevel) * 20;
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(
                Component.translatable("ui.irons_spellbooks.effect_length", Utils.timeFromTicks(durationTicks(spellLevel), 1)),
                Component.translatable("ui.arcane_additions.golem_form.1"),
                Component.translatable("ui.arcane_additions.golem_form.2"),
                Component.translatable("ui.arcane_additions.golem_form.3"));
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource source, MagicData data) {
        if (caster instanceof ServerPlayer sp) {
            if (FormState.current(sp) == FormState.GOLEM) {
                FormState.clear(sp);
            } else {
                FormState.set(sp, FormState.GOLEM, durationTicks(spellLevel));
            }
            level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.IRON_GOLEM_REPAIR, SoundSource.PLAYERS, 1.0F, 0.7F);
            if (level instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.POOF, sp.getX(), sp.getY() + 1, sp.getZ(), 30, 0.5, 0.8, 0.5, 0.05);
            }
        }
        super.onCast(level, spellLevel, caster, source, data);
    }
}
