package com.arcane.additions.spells;

import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.spells.*;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.capabilities.magic.TargetEntityCastData;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

import java.util.List;

/** Life Swap: you and the target swap health percentages. */
@AutoSpellConfig
public class LifeSwapSpell extends AddonSpell {
    public LifeSwapSpell() {
        super("life_swap", SpellRarity.EPIC, SchoolRegistry.ELDRITCH_RESOURCE, 3, 90,
                CastType.LONG, 20, 60, 10, 1, 0);
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(Component.translatable("ui.arcane_additions.life_swap"));
    }

    @Override
    public boolean checkPreCastConditions(Level level, int spellLevel, LivingEntity entity, MagicData data) {
        return Utils.preCastTargetHelper(level, entity, data, this, 20, .35f);
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource source, MagicData data) {
        if (data.getAdditionalCastData() instanceof TargetEntityCastData td && level instanceof ServerLevel sl) {
            LivingEntity target = td.getTarget(sl);
            if (target != null) {
                float casterRatio = caster.getHealth() / caster.getMaxHealth();
                float targetRatio = target.getHealth() / target.getMaxHealth();
                caster.setHealth(Math.max(1f, targetRatio * caster.getMaxHealth()));
                target.setHealth(Math.max(1f, casterRatio * target.getMaxHealth()));
                sl.sendParticles(ParticleTypes.PORTAL, caster.getX(), caster.getY() + 1, caster.getZ(), 30, 0.4, 0.6, 0.4, 0.3);
                sl.sendParticles(ParticleTypes.PORTAL, target.getX(), target.getY() + 1, target.getZ(), 30, 0.4, 0.6, 0.4, 0.3);
            }
        }
        super.onCast(level, spellLevel, caster, source, data);
    }
}
