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
 * Play Dead: while it is equipped, a deadly hit with at least 200 mana left does not kill you. The 200 mana are spent,
 * you fall down as if dead (enemies lose interest, nothing can hurt you) and every second the hunger bar pays for
 * health and mana. Sneak to get up again, on the spot. Casting it yourself starts the same state.
 */
@AutoSpellConfig
public class PlayDeadSpell extends AddonSpell {
    public PlayDeadSpell() {
        super("play_dead", SpellRarity.LEGENDARY, SchoolRegistry.BLOOD_RESOURCE, 1, 60,
                CastType.INSTANT, 0, 200, 0, 1, 0);
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(
                Component.translatable("ui.arcane_additions.play_dead.auto"),
                Component.translatable("ui.arcane_additions.play_dead.recover"),
                Component.translatable("ui.arcane_additions.play_dead.revive"),
                Component.translatableWithFallback("ui.arcane_additions.play_dead.toggle",
                        "スニーク+詠唱(または /playdead on・off)で自動発動を切り替え"));
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource source, MagicData data) {
        if (caster instanceof ServerPlayer sp) {
            PlayDeadHandler.start(sp, false); // the mana of the cast has been paid already
        }
        super.onCast(level, spellLevel, caster, source, data);
    }
}
