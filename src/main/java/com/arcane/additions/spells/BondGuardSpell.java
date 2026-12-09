package com.arcane.additions.spells;

import com.arcane.additions.ArcaneHandler;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.spells.*;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.capabilities.magic.TargetEntityCastData;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

import java.util.List;

/** Bond Guard: bond with an ally player; you take a share of the damage they receive. */
@AutoSpellConfig
public class BondGuardSpell extends AddonSpell {
    private static final int DURATION_TICKS = 300;

    public BondGuardSpell() {
        super("bond_guard", SpellRarity.RARE, SchoolRegistry.HOLY_RESOURCE, 5, 50,
                CastType.LONG, 20, 35, 8, 5, 1);
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(
                Component.translatable("ui.irons_spellbooks.effect_length", Utils.timeFromTicks(DURATION_TICKS, 1)),
                Component.translatable("ui.arcane_additions.bond_share", (int) (getRatio(spellLevel, caster) * 100)));
    }

    @Override
    public boolean checkPreCastConditions(Level level, int spellLevel, LivingEntity entity, MagicData data) {
        if (!Utils.preCastTargetHelper(level, entity, data, this, 24, .35f)) return false;
        if (data.getAdditionalCastData() instanceof TargetEntityCastData td && level instanceof ServerLevel sl) {
            LivingEntity target = td.getTarget(sl);
            return target instanceof ServerPlayer && target != entity;
        }
        return false;
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource source, MagicData data) {
        if (data.getAdditionalCastData() instanceof TargetEntityCastData td && level instanceof ServerLevel sl) {
            LivingEntity target = td.getTarget(sl);
            if (target instanceof ServerPlayer ally) {
                var t = ally.getPersistentData();
                t.putLong(ArcaneHandler.BOND_END, level.getGameTime() + DURATION_TICKS);
                t.putFloat(ArcaneHandler.BOND_RATIO, getRatio(spellLevel, caster));
                t.putString(ArcaneHandler.BOND_GUARDIAN, caster.getUUID().toString());
                sl.sendParticles(ParticleTypes.HEART, ally.getX(), ally.getY() + 1.5, ally.getZ(), 8, 0.4, 0.4, 0.4, 0.0);
                sl.sendParticles(ParticleTypes.HEART, caster.getX(), caster.getY() + 1.5, caster.getZ(), 8, 0.4, 0.4, 0.4, 0.0);
            }
        }
        super.onCast(level, spellLevel, caster, source, data);
    }

    private float getRatio(int spellLevel, LivingEntity caster) {
        return Math.min(getSpellPower(spellLevel, caster) / 10f, 0.9f);
    }
}
