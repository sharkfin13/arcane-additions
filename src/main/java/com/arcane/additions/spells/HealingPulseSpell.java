package com.arcane.additions.spells;

import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.spells.*;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.damage.DamageSources;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

import java.util.List;

/** 癒しの波動: 自分と周りの味方(プレイヤー等)を回復する。 */
@AutoSpellConfig
public class HealingPulseSpell extends AddonSpell {
    public HealingPulseSpell() {
        super("healing_pulse", SpellRarity.UNCOMMON, SchoolRegistry.HOLY_RESOURCE, 5, 20,
                CastType.LONG, 30, 30, 8, 4, 1);
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(
                Component.translatable("ui.irons_spellbooks.healing", Utils.stringTruncation(getSpellPower(spellLevel, caster), 1)),
                Component.translatable("ui.irons_spellbooks.radius", 6));
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource source, MagicData data) {
        float heal = getSpellPower(spellLevel, caster);
        double radius = 6;
        for (LivingEntity ally : level.getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(radius))) {
            if (ally == caster || (DamageSources.isFriendlyFireBetween(caster, ally) && ally.distanceToSqr(caster) <= radius * radius)) {
                ally.heal(heal);
                if (level instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, ally.getX(), ally.getY() + 1, ally.getZ(), 10, 0.4, 0.6, 0.4, 0.02);
                }
            }
        }
        super.onCast(level, spellLevel, caster, source, data);
    }
}
