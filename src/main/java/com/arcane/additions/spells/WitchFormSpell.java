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
 * Witch Form: turn into a hooded witch. Your spells get much stronger, in exchange for a weak punch and more physical
 * damage taken, and you are a little slower. Casting it again ends the form.
 */
@AutoSpellConfig
public class WitchFormSpell extends AddonSpell {
    public WitchFormSpell() {
        super("witch_form", SpellRarity.EPIC, SchoolRegistry.ELDRITCH_RESOURCE, 5, 40,
                CastType.INSTANT, 0, 40, 10, 1, 0);
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(
                Component.translatable("ui.irons_spellbooks.effect_length", Utils.timeFromTicks(GolemFormSpell.durationTicks(spellLevel), 1)),
                Component.translatable("ui.arcane_additions.witch_form.1"),
                Component.translatable("ui.arcane_additions.witch_form.2"));
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource source, MagicData data) {
        if (caster instanceof ServerPlayer sp) {
            if (FormState.current(sp) == FormState.WITCH) {
                FormState.clear(sp);
            } else {
                FormState.set(sp, FormState.WITCH, GolemFormSpell.durationTicks(spellLevel));
            }
            level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.WITCH_DRINK, SoundSource.PLAYERS, 1.0F, 0.8F);
            if (level instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.WITCH, sp.getX(), sp.getY() + 1, sp.getZ(), 40, 0.5, 0.8, 0.5, 0.1);
            }
        }
        super.onCast(level, spellLevel, caster, source, data);
    }
}
