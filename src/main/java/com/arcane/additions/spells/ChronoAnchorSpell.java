package com.arcane.additions.spells;

import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.spells.*;
import io.redspace.ironsspellbooks.api.util.Utils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Chrono Anchor: drops an anchor on your position and health. When the time is up you are pulled back to that spot
 * and the damage you took meanwhile is undone (health never goes down, only back up to the recorded value).
 */
@AutoSpellConfig
public class ChronoAnchorSpell extends AddonSpell {
    public ChronoAnchorSpell() {
        super("chrono_anchor", SpellRarity.EPIC, SchoolRegistry.ENDER_RESOURCE, 5, 25,
                CastType.INSTANT, 0, 50, 10, 1, 0);
    }

    static int delayTicks(int spellLevel) {
        return (4 + spellLevel) * 20;
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(
                Component.translatable("ui.arcane_additions.anchor.delay", Utils.timeFromTicks(delayTicks(spellLevel), 1)),
                Component.translatable("ui.arcane_additions.anchor.rewind"));
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource source, MagicData data) {
        if (caster instanceof ServerPlayer sp) {
            ChronoAnchorHandler.set(sp, delayTicks(spellLevel));
        }
        super.onCast(level, spellLevel, caster, source, data);
    }
}
