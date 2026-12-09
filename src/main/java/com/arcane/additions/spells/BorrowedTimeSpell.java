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

/** Borrowed Time: all damage is postponed; when the spell ends you repay part of it (never lethal). */
@AutoSpellConfig
public class BorrowedTimeSpell extends AddonSpell {
    public BorrowedTimeSpell() {
        super("borrowed_time", SpellRarity.EPIC, SchoolRegistry.HOLY_RESOURCE, 5, 60,
                CastType.INSTANT, 0, 40, 10, 4, 1);
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(
                Component.translatable("ui.irons_spellbooks.effect_length", Utils.timeFromTicks(getDuration(spellLevel, caster), 1)),
                Component.translatable("ui.arcane_additions.repay", (int) (getRatio(spellLevel) * 100)));
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource source, MagicData data) {
        var t = caster.getPersistentData();
        t.putLong(ArcaneHandler.DEBT_END, level.getGameTime() + getDuration(spellLevel, caster));
        t.putFloat(ArcaneHandler.DEBT_SUM, 0f);
        t.putFloat(ArcaneHandler.DEBT_RATIO, getRatio(spellLevel));
        if (level instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.END_ROD, caster.getX(), caster.getY() + 1, caster.getZ(), 30, 0.5, 0.8, 0.5, 0.05);
        }
        super.onCast(level, spellLevel, caster, source, data);
    }

    private int getDuration(int spellLevel, LivingEntity caster) {
        return (int) (getSpellPower(spellLevel, caster) * 20);
    }

    private float getRatio(int spellLevel) {
        return Math.max(0.3f, 0.9f - 0.1f * (spellLevel - 1));
    }
}
