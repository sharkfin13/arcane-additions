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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

import java.util.List;

/** 氷結のノヴァ: 自分の周囲を凍らせてダメージ+鈍足。 */
@AutoSpellConfig
public class FrostNovaSpell extends AddonSpell {
    public FrostNovaSpell() {
        super("frost_nova", SpellRarity.UNCOMMON, SchoolRegistry.ICE_RESOURCE, 5, 15,
                CastType.INSTANT, 0, 25, 8, 4, 1);
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(
                Component.translatable("ui.irons_spellbooks.damage", Utils.stringTruncation(getSpellPower(spellLevel, caster), 1)),
                Component.translatable("ui.irons_spellbooks.radius", getRadius(spellLevel)));
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource source, MagicData data) {
        float radius = getRadius(spellLevel);
        float damage = getSpellPower(spellLevel, caster);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(radius))) {
            if (victim == caster || victim.distanceToSqr(caster) > radius * radius) continue;
            if (DamageSources.applyDamage(victim, damage, getDamageSource(caster))) {
                victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60 + spellLevel * 20, 2));
                victim.setTicksFrozen(victim.getTicksRequiredToFreeze() + 40);
            }
        }
        if (level instanceof ServerLevel sl) {
            for (int i = 0; i < 80; i++) {
                double a = Math.PI * 2 * i / 80.0;
                sl.sendParticles(ParticleTypes.SNOWFLAKE, caster.getX() + Math.cos(a) * radius, caster.getY() + 0.3,
                        caster.getZ() + Math.sin(a) * radius, 2, 0.1, 0.2, 0.1, 0.02);
            }
        }
        super.onCast(level, spellLevel, caster, source, data);
    }

    private int getRadius(int spellLevel) {
        return 3 + spellLevel;
    }
}
