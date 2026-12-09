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
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** 重力の渦: 視線の先に敵を引き寄せ、少しダメージを与える。 */
@AutoSpellConfig
public class GravityWellSpell extends AddonSpell {
    public GravityWellSpell() {
        super("gravity_well", SpellRarity.EPIC, SchoolRegistry.ENDER_RESOURCE, 4, 25,
                CastType.LONG, 20, 45, 12, 3, 1);
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(
                Component.translatable("ui.irons_spellbooks.damage", Utils.stringTruncation(getSpellPower(spellLevel, caster), 1)),
                Component.translatable("ui.irons_spellbooks.radius", getRadius(spellLevel)));
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource source, MagicData data) {
        Vec3 center = Utils.getTargetBlock(level, caster, ClipContext.Fluid.NONE, 24).getLocation();
        float radius = getRadius(spellLevel);
        float damage = getSpellPower(spellLevel, caster);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(radius))) {
            if (victim == caster || victim.position().distanceTo(center) > radius) continue;
            if (DamageSources.applyDamage(victim, damage, getDamageSource(caster))) {
                Vec3 pull = center.subtract(victim.position()).scale(0.35);
                victim.setDeltaMovement(victim.getDeltaMovement().add(pull.x, Math.min(pull.y + 0.2, 0.8), pull.z));
                victim.hurtMarked = true;
            }
        }
        if (level instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.REVERSE_PORTAL, center.x, center.y + 0.5, center.z, 80, radius / 2, 0.6, radius / 2, 0.15);
        }
        super.onCast(level, spellLevel, caster, source, data);
    }

    private int getRadius(int spellLevel) {
        return 3 + spellLevel;
    }
}
