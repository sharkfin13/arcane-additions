package com.arcane.additions.spells;

import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.spells.AutoSpellConfig;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.CastType;
import io.redspace.ironsspellbooks.api.spells.SpellRarity;
import io.redspace.ironsspellbooks.api.util.Utils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Time Stop: for a few seconds everything around the caster stands still, and the damage dealt to the frozen is
 * stored and lands all at once when time moves again (see {@link TimeStopHandler}). It is not found anywhere in the
 * world: the only ways to get it are the creative tab of this addon and the Random Scroll.
 */
@AutoSpellConfig
public class TimeStopSpell extends AddonSpell {
    public TimeStopSpell() {
        super("time_stop", SpellRarity.LEGENDARY, SchoolRegistry.ENDER_RESOURCE, 5, 120,
                CastType.INSTANT, 0, 150, 25, 1, 0);
    }

    public static int durationTicks(int spellLevel) {
        return (3 + spellLevel) * 20;
    }

    public static int radius(int spellLevel) {
        return 10 + 4 * spellLevel;
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(
                Component.translatable("ui.irons_spellbooks.effect_length", Utils.timeFromTicks(durationTicks(spellLevel), 1)),
                Component.translatable("ui.arcane_additions.timestop.radius", radius(spellLevel)),
                Component.translatable("ui.arcane_additions.timestop.effect"));
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource source, MagicData data) {
        if (!level.isClientSide) {
            TimeStopHandler.start(caster, durationTicks(spellLevel), radius(spellLevel));
        }
        super.onCast(level, spellLevel, caster, source, data);
    }
}
