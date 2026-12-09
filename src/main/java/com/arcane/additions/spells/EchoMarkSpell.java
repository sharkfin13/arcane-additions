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

/** Echo Mark: records all damage the target takes for 5 seconds, then replays a share of it. */
@AutoSpellConfig
public class EchoMarkSpell extends AddonSpell {
    private static final int DURATION_TICKS = 100;

    public EchoMarkSpell() {
        super("echo_mark", SpellRarity.RARE, SchoolRegistry.ENDER_RESOURCE, 5, 30,
                CastType.INSTANT, 0, 35, 8, 5, 1);
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(
                Component.translatable("ui.irons_spellbooks.effect_length", Utils.timeFromTicks(DURATION_TICKS, 1)),
                Component.translatable("ui.arcane_additions.echo_ratio", (int) (getRatio(spellLevel, caster) * 100)));
    }

    @Override
    public boolean checkPreCastConditions(Level level, int spellLevel, LivingEntity entity, MagicData data) {
        return Utils.preCastTargetHelper(level, entity, data, this, 24, .35f);
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource source, MagicData data) {
        if (data.getAdditionalCastData() instanceof TargetEntityCastData td && level instanceof ServerLevel sl) {
            LivingEntity target = td.getTarget(sl);
            if (target != null) {
                var t = target.getPersistentData();
                t.putLong(ArcaneHandler.ECHO_END, level.getGameTime() + DURATION_TICKS);
                t.putFloat(ArcaneHandler.ECHO_SUM, 0f);
                t.putFloat(ArcaneHandler.ECHO_RATIO, getRatio(spellLevel, caster));
                t.putString(ArcaneHandler.ECHO_BY, caster.getUUID().toString());
                sl.sendParticles(ParticleTypes.PORTAL, target.getX(), target.getY() + target.getBbHeight() / 2, target.getZ(), 40, 0.4, 0.6, 0.4, 0.3);
            }
        }
        super.onCast(level, spellLevel, caster, source, data);
    }

    private float getRatio(int spellLevel, LivingEntity caster) {
        return Math.min(getSpellPower(spellLevel, caster) / 10f, 1.5f);
    }
}
