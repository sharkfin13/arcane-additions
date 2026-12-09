package com.arcane.additions.spells;

import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.spells.*;
import io.redspace.ironsspellbooks.api.util.Utils;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

import java.util.List;

/** 炎の加護: 一定時間、耐火と攻撃力アップ。 */
@AutoSpellConfig
public class FlameWardSpell extends AddonSpell {
    public FlameWardSpell() {
        super("flame_ward", SpellRarity.UNCOMMON, SchoolRegistry.FIRE_RESOURCE, 4, 40,
                CastType.INSTANT, 0, 30, 10, 15, 5);
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(Component.translatable("ui.irons_spellbooks.effect_length", Utils.timeFromTicks(getDuration(spellLevel, caster), 1)));
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource source, MagicData data) {
        int duration = getDuration(spellLevel, caster);
        caster.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, duration, 0));
        caster.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, duration, Math.min(spellLevel - 1, 2)));
        if (level instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.FLAME, caster.getX(), caster.getY() + 1, caster.getZ(), 40, 0.5, 0.8, 0.5, 0.05);
        }
        super.onCast(level, spellLevel, caster, source, data);
    }

    private int getDuration(int spellLevel, LivingEntity caster) {
        return (int) (getSpellPower(spellLevel, caster) * 20);
    }
}
