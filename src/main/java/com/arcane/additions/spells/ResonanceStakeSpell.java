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
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Resonance Stake: a stake that strikes the nearest enemy whenever you cast a spell near it. */
@AutoSpellConfig
public class ResonanceStakeSpell extends AddonSpell {
    private static final int DURATION_TICKS = 400;

    public ResonanceStakeSpell() {
        super("resonance_stake", SpellRarity.RARE, SchoolRegistry.EVOCATION_RESOURCE, 5, 40,
                CastType.INSTANT, 0, 40, 8, 5, 1);
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(
                Component.translatable("ui.irons_spellbooks.effect_length", Utils.timeFromTicks(DURATION_TICKS, 1)),
                Component.translatable("ui.arcane_additions.stake_charges", getCharges(spellLevel)));
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource source, MagicData data) {
        Vec3 pos = Utils.getTargetBlock(level, caster, ClipContext.Fluid.NONE, 20).getLocation();
        var t = caster.getPersistentData();
        t.putLong(ArcaneHandler.STAKE_END, level.getGameTime() + DURATION_TICKS);
        t.putInt(ArcaneHandler.STAKE_CHARGES, getCharges(spellLevel));
        t.putFloat(ArcaneHandler.STAKE_POWER, getSpellPower(spellLevel, caster) / 5f);
        t.putDouble(ArcaneHandler.STAKE_X, pos.x);
        t.putDouble(ArcaneHandler.STAKE_Y, pos.y);
        t.putDouble(ArcaneHandler.STAKE_Z, pos.z);
        t.putString(ArcaneHandler.STAKE_DIM, level.dimension().location().toString());
        if (level instanceof ServerLevel sl) {
            for (int i = 0; i < 10; i++) {
                sl.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y + i * 0.2, pos.z, 1, 0.05, 0, 0.05, 0.0);
            }
        }
        super.onCast(level, spellLevel, caster, source, data);
    }

    private int getCharges(int spellLevel) {
        return 3 + spellLevel / 2;
    }
}
