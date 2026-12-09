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

/** Overcharge: your next spell within 15 seconds gains spell levels but costs double mana. */
@AutoSpellConfig
public class OverchargeSpell extends AddonSpell {
    private static final int WINDOW_TICKS = 300;

    public OverchargeSpell() {
        super("overcharge", SpellRarity.RARE, SchoolRegistry.LIGHTNING_RESOURCE, 5, 45,
                CastType.INSTANT, 0, 15, 5, 1, 0);
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(
                Component.translatable("ui.irons_spellbooks.effect_length", Utils.timeFromTicks(WINDOW_TICKS, 1)),
                Component.translatable("ui.arcane_additions.overcharge", getBonus(spellLevel)));
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource source, MagicData data) {
        var t = caster.getPersistentData();
        t.putLong(ArcaneHandler.OVER_END, level.getGameTime() + WINDOW_TICKS);
        t.putInt(ArcaneHandler.OVER_BONUS, getBonus(spellLevel));
        if (level instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, caster.getX(), caster.getY() + 1, caster.getZ(), 40, 0.5, 0.8, 0.5, 0.2);
        }
        super.onCast(level, spellLevel, caster, source, data);
    }

    private int getBonus(int spellLevel) {
        return 1 + spellLevel / 3;
    }
}
