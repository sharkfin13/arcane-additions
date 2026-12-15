package com.arcane.additions.spells;

import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.spells.*;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Venom Chalice: a passive spell. While it is equipped (spellbook, ring, held item or armor) poison cannot hurt you, and
 * drinking poison (a poison potion, a spider eye, a pufferfish, ...) turns it into strength for a while: attack,
 * attack speed, movement speed and spell power go up. The higher its level (its rarity) and the stronger the poison,
 * the bigger the bonus. Casting it only tells you what you have right now.
 */
@AutoSpellConfig
public class VenomChaliceSpell extends AddonSpell {
    public VenomChaliceSpell() {
        super("venom_chalice", SpellRarity.COMMON, SchoolRegistry.NATURE_RESOURCE, 5, 0,
                CastType.INSTANT, 0, 0, 0, 1, 0);
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        int pct = Math.round(VenomChaliceHandler.baseBonus(spellLevel) * 100F);
        return List.of(
                Component.translatable("ui.arcane_additions.venom.immune"),
                Component.translatable("ui.arcane_additions.venom.bonus", pct),
                Component.translatable("ui.arcane_additions.venom.strength"));
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource source, MagicData data) {
        if (caster instanceof ServerPlayer sp) {
            VenomChaliceHandler.report(sp);
        }
        super.onCast(level, spellLevel, caster, source, data);
    }
}
