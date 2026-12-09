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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

import java.util.List;

/** Delayed Bomb: plants a bomb on the target that explodes the moment it stands still. */
@AutoSpellConfig
public class DelayedBombSpell extends AddonSpell {
    private static final int DURATION_TICKS = 300;

    public DelayedBombSpell() {
        super("delayed_bomb", SpellRarity.RARE, SchoolRegistry.FIRE_RESOURCE, 5, 35,
                CastType.LONG, 15, 35, 8, 10, 3);
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(
                Component.translatable("ui.irons_spellbooks.damage", Utils.stringTruncation(getSpellPower(spellLevel, caster), 1)),
                Component.translatable("ui.irons_spellbooks.radius", ArcaneHandler.BOMB_RADIUS),
                Component.translatable("ui.irons_spellbooks.effect_length", Utils.timeFromTicks(DURATION_TICKS, 1)));
    }

    @Override
    public boolean checkPreCastConditions(Level level, int spellLevel, LivingEntity entity, MagicData data) {
        return Utils.preCastTargetHelper(level, entity, data, this, 28, .35f);
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource source, MagicData data) {
        if (data.getAdditionalCastData() instanceof TargetEntityCastData td && level instanceof ServerLevel sl) {
            LivingEntity target = td.getTarget(sl);
            if (target != null) {
                long now = level.getGameTime();
                var t = target.getPersistentData();
                t.putLong(ArcaneHandler.BOMB_END, now + DURATION_TICKS);
                t.putLong(ArcaneHandler.BOMB_ARM, now + 20);
                t.putString(ArcaneHandler.BOMB_BY, caster.getUUID().toString());
                t.putFloat(ArcaneHandler.BOMB_DAMAGE, getSpellPower(spellLevel, caster));
                t.putDouble(ArcaneHandler.BOMB_X, target.getX());
                t.putDouble(ArcaneHandler.BOMB_Z, target.getZ());
                t.putInt(ArcaneHandler.BOMB_STILL, 0);
                sl.sendParticles(ParticleTypes.LARGE_SMOKE, target.getX(), target.getY() + target.getBbHeight() + 0.2, target.getZ(), 25, 0.3, 0.2, 0.3, 0.03);
                sl.sendParticles(ParticleTypes.FLAME, target.getX(), target.getY() + target.getBbHeight() + 0.3, target.getZ(), 20, 0.3, 0.2, 0.3, 0.05);
            }
        }
        super.onCast(level, spellLevel, caster, source, data);
    }
}
