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
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** 毒花の開花: 視線の先に毒の花粉をまき散らす。 */
@AutoSpellConfig
public class VenomBloomSpell extends AddonSpell {
    public VenomBloomSpell() {
        super("venom_bloom", SpellRarity.COMMON, SchoolRegistry.NATURE_RESOURCE, 5, 18,
                CastType.INSTANT, 0, 20, 6, 3, 1);
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(
                Component.translatable("ui.irons_spellbooks.damage", Utils.stringTruncation(getSpellPower(spellLevel, caster), 1)),
                Component.translatable("ui.irons_spellbooks.radius", 3));
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource source, MagicData data) {
        Vec3 center = Utils.getTargetBlock(level, caster, ClipContext.Fluid.NONE, 20).getLocation();
        float damage = getSpellPower(spellLevel, caster);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(3))) {
            if (victim == caster || victim.position().distanceTo(center) > 3.5) continue;
            if (DamageSources.applyDamage(victim, damage, getDamageSource(caster))) {
                victim.addEffect(new MobEffectInstance(MobEffects.POISON, 80 + spellLevel * 40, 1));
            }
        }
        if (level instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, center.x, center.y + 0.5, center.z, 60, 1.5, 0.5, 1.5, 0.02);
            sl.sendParticles(ParticleTypes.ITEM_SLIME, center.x, center.y + 0.5, center.z, 30, 1.5, 0.5, 1.5, 0.02);
        }
        super.onCast(level, spellLevel, caster, source, data);
    }
}
