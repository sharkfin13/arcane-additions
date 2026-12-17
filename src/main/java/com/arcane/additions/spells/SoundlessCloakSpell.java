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
 * Soundless Cloak: the worn version of the Soundless Veil. For a while no sound comes from you (steps, hits, the
 * sounds you make) and nothing you do is felt as a vibration by Wardens and sculk blocks. The silence goes with you.
 */
@AutoSpellConfig
public class SoundlessCloakSpell extends AddonSpell {
    /** How far from the wearer a sound still counts as theirs (the zone is centred on their body). */
    static final float RADIUS = 1.8F;

    public SoundlessCloakSpell() {
        super("soundless_cloak", SpellRarity.RARE, SchoolRegistry.ENDER_RESOURCE, 5, 25,
                CastType.INSTANT, 0, 40, 8, 1, 0);
    }

    public static int durationTicks(int spellLevel) {
        return (15 + 5 * spellLevel) * 20;
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(
                Component.translatable("ui.irons_spellbooks.effect_length", Utils.timeFromTicks(durationTicks(spellLevel), 1)),
                Component.translatable("ui.arcane_additions.cloak.effect"));
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource source, MagicData data) {
        if (level instanceof ServerLevel sl) {
            SoundlessVeilHandler.addFollow(sl, caster, RADIUS, durationTicks(spellLevel));
        }
        super.onCast(level, spellLevel, caster, source, data);
    }
}
