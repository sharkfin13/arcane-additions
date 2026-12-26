package com.arcane.additions.spells;

import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.spells.AutoSpellConfig;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.CastType;
import io.redspace.ironsspellbooks.api.spells.SpellRarity;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

import java.util.List;

/** Time Wager: a time screen opens; for the time you choose, the drops of the enemies you kill are multiplied. */
@AutoSpellConfig
public class TimeWagerSpell extends AddonSpell {
    public TimeWagerSpell() {
        super("time_wager", SpellRarity.EPIC, SchoolRegistry.ENDER_RESOURCE, 1, 90,
                CastType.INSTANT, 0, 120, 0, 1, 0);
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(
                Component.translatable("ui.arcane_additions.wager.effect"),
                Component.translatable("ui.arcane_additions.wager.range"));
    }

    @Override
    public boolean checkPreCastConditions(Level level, int spellLevel, LivingEntity entity, MagicData data) {
        if (level.isClientSide || !(entity instanceof ServerPlayer sp)) return true;
        if (WagerHandler.active(sp)) {
            sp.displayClientMessage(Component.translatable("ui.arcane_additions.wager.already").withStyle(ChatFormatting.RED), true);
            return false;
        }
        return true;
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource source, MagicData data) {
        if (caster instanceof ServerPlayer sp) WagerHandler.allow(sp);
        super.onCast(level, spellLevel, caster, source, data);
    }
}
