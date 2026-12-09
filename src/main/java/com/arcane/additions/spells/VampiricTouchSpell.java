package com.arcane.additions.spells;

import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.spells.*;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.capabilities.magic.TargetEntityCastData;
import io.redspace.ironsspellbooks.damage.DamageSources;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

import java.util.List;

/** 吸血の手: 相手にダメージを与え、その半分だけ自分が回復する。 */
@AutoSpellConfig
public class VampiricTouchSpell extends AddonSpell {
    public VampiricTouchSpell() {
        super("vampiric_touch", SpellRarity.RARE, SchoolRegistry.BLOOD_RESOURCE, 5, 12,
                CastType.INSTANT, 0, 20, 6, 5, 2);
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        float dmg = getSpellPower(spellLevel, caster);
        return List.of(
                Component.translatable("ui.irons_spellbooks.damage", Utils.stringTruncation(dmg, 1)),
                Component.translatable("ui.irons_spellbooks.healing", Utils.stringTruncation(dmg / 2, 1)));
    }

    @Override
    public boolean checkPreCastConditions(Level level, int spellLevel, LivingEntity entity, MagicData data) {
        return Utils.preCastTargetHelper(level, entity, data, this, 6, .35f);
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource source, MagicData data) {
        if (data.getAdditionalCastData() instanceof TargetEntityCastData td && level instanceof ServerLevel sl) {
            LivingEntity target = td.getTarget(sl);
            if (target != null) {
                float dmg = getSpellPower(spellLevel, caster);
                if (DamageSources.applyDamage(target, dmg, getDamageSource(caster))) {
                    caster.heal(dmg / 2f);
                    sl.sendParticles(ParticleTypes.DAMAGE_INDICATOR, target.getX(), target.getY() + target.getBbHeight() / 2, target.getZ(), 8, 0.3, 0.3, 0.3, 0.1);
                    sl.sendParticles(ParticleTypes.HEART, caster.getX(), caster.getY() + 1.5, caster.getZ(), 4, 0.3, 0.3, 0.3, 0.05);
                }
            }
        }
        super.onCast(level, spellLevel, caster, source, data);
    }
}
