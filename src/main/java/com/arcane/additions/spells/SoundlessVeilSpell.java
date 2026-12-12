package com.arcane.additions.spells;

import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.spells.*;
import io.redspace.ironsspellbooks.api.util.Utils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Soundless Veil: a sphere of silence around the spot where it is cast. Inside it no sound is heard by anyone and no
 * sound is felt as a vibration by Wardens, sculk sensors and sculk shriekers.
 */
@AutoSpellConfig
public class SoundlessVeilSpell extends AddonSpell {
    public SoundlessVeilSpell() {
        super("soundless_veil", SpellRarity.EPIC, SchoolRegistry.ENDER_RESOURCE, 5, 30,
                CastType.INSTANT, 0, 60, 10, 1, 0);
    }

    public static int radius(int spellLevel) {
        return 6 + 2 * spellLevel;
    }

    public static int durationTicks(int spellLevel) {
        return (10 + 5 * spellLevel) * 20;
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(
                Component.translatable("ui.arcane_additions.veil.radius", radius(spellLevel)),
                Component.translatable("ui.irons_spellbooks.effect_length", Utils.timeFromTicks(durationTicks(spellLevel), 1)),
                Component.translatable("ui.arcane_additions.veil.effect"));
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource source, MagicData data) {
        if (level instanceof ServerLevel sl) {
            SoundlessVeilHandler.add(sl, caster.getX(), caster.getY() + 0.5, caster.getZ(), radius(spellLevel), durationTicks(spellLevel));
        }
        super.onCast(level, spellLevel, caster, source, data);
    }
}
