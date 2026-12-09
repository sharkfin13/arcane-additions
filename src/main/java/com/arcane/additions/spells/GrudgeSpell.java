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

/** Grudge: whoever hurts you becomes marked and takes extra damage from you for a while. */
@AutoSpellConfig
public class GrudgeSpell extends AddonSpell {
    private static final int DURATION_TICKS = 400;

    public GrudgeSpell() {
        super("grudge", SpellRarity.UNCOMMON, SchoolRegistry.BLOOD_RESOURCE, 5, 40,
                CastType.INSTANT, 0, 25, 6, 20, 5);
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(
                Component.translatable("ui.irons_spellbooks.effect_length", Utils.timeFromTicks(DURATION_TICKS, 1)),
                Component.translatable("ui.arcane_additions.grudge_bonus", (int) getBonus(spellLevel, caster)));
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource source, MagicData data) {
        var t = caster.getPersistentData();
        t.putLong(ArcaneHandler.GRUDGE_END, level.getGameTime() + DURATION_TICKS);
        t.putFloat(ArcaneHandler.GRUDGE_BONUS, getBonus(spellLevel, caster) / 100f);
        if (level instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.ANGRY_VILLAGER, caster.getX(), caster.getY() + 2, caster.getZ(), 6, 0.4, 0.2, 0.4, 0.0);
        }
        super.onCast(level, spellLevel, caster, source, data);
    }

    private float getBonus(int spellLevel, LivingEntity caster) {
        return getSpellPower(spellLevel, caster);
    }
}
