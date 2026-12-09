package com.arcane.additions.spells;

import com.arcane.additions.ArcaneHandler;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.spells.*;
import io.redspace.ironsspellbooks.api.util.Utils;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

import java.util.List;

/** Price of Silence: you cannot cast for 5 seconds; afterwards your next spell is stronger and half price. */
@AutoSpellConfig
public class PriceOfSilenceSpell extends AddonSpell {
    private static final int SILENCE_TICKS = 100;

    public PriceOfSilenceSpell() {
        super("price_of_silence", SpellRarity.RARE, SchoolRegistry.ICE_RESOURCE, 5, 60,
                CastType.INSTANT, 0, 10, 0, 1, 0);
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(
                Component.translatable("ui.irons_spellbooks.effect_length", Utils.timeFromTicks(SILENCE_TICKS, 1)),
                Component.translatable("ui.arcane_additions.silence_boost", getBonus(spellLevel)));
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource source, MagicData data) {
        var t = caster.getPersistentData();
        t.putLong(ArcaneHandler.SILENCE_END, level.getGameTime() + SILENCE_TICKS);
        t.putInt(ArcaneHandler.SILENCE_BONUS, getBonus(spellLevel));
        if (level instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.SNOWFLAKE, caster.getX(), caster.getY() + 1, caster.getZ(), 30, 0.5, 0.8, 0.5, 0.02);
        }
        super.onCast(level, spellLevel, caster, source, data);
    }

    private int getBonus(int spellLevel) {
        return 2 + spellLevel / 2;
    }
}
