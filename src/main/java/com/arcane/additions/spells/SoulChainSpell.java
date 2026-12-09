package com.arcane.additions.spells;

import com.arcane.additions.ArcaneHandler;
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

/** Soul Chain: links the target and nearby enemies; damage to one is shared with the rest. */
@AutoSpellConfig
public class SoulChainSpell extends AddonSpell {
    private static final int MAX_LINKED = 5;
    private static final float SHARE = 0.6f;

    public SoulChainSpell() {
        super("soul_chain", SpellRarity.EPIC, SchoolRegistry.BLOOD_RESOURCE, 4, 45,
                CastType.LONG, 25, 50, 10, 8, 2);
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(
                Component.translatable("ui.irons_spellbooks.effect_length", Utils.timeFromTicks(getDuration(spellLevel, caster), 1)),
                Component.translatable("ui.irons_spellbooks.max_victims", MAX_LINKED),
                Component.translatable("ui.arcane_additions.chain_share", (int) (SHARE * 100)));
    }

    @Override
    public boolean checkPreCastConditions(Level level, int spellLevel, LivingEntity entity, MagicData data) {
        return Utils.preCastTargetHelper(level, entity, data, this, 30, .35f);
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource source, MagicData data) {
        if (data.getAdditionalCastData() instanceof TargetEntityCastData td && level instanceof ServerLevel sl) {
            LivingEntity target = td.getTarget(sl);
            if (target != null) {
                long now = level.getGameTime();
                long end = now + getDuration(spellLevel, caster);
                String group = caster.getUUID() + ":" + now;
                int linked = 0;
                List<LivingEntity> candidates = level.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(6));
                candidates.sort((a, b) -> Double.compare(a.distanceToSqr(target), b.distanceToSqr(target)));
                for (LivingEntity c : candidates) {
                    if (linked >= MAX_LINKED) break;
                    if (c == caster || DamageSources.isFriendlyFireBetween(caster, c)) continue;
                    var t = c.getPersistentData();
                    t.putLong(ArcaneHandler.CHAIN_END, end);
                    t.putString(ArcaneHandler.CHAIN_GROUP, group);
                    t.putFloat(ArcaneHandler.CHAIN_SHARE, SHARE);
                    sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, c.getX(), c.getY() + c.getBbHeight() / 2, c.getZ(), 15, 0.3, 0.5, 0.3, 0.03);
                    linked++;
                }
            }
        }
        super.onCast(level, spellLevel, caster, source, data);
    }

    private int getDuration(int spellLevel, LivingEntity caster) {
        return (int) (getSpellPower(spellLevel, caster) * 20);
    }
}
