package com.arcane.additions.spells;

import com.arcane.additions.TraitHandler;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.spells.AutoSpellConfig;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.CastType;
import io.redspace.ironsspellbooks.api.spells.SpellRarity;
import io.redspace.ironsspellbooks.api.util.Utils;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Amanojaku (the contrary one): for a while the traits of the caster are turned inside out. What a trait raised is
 * lowered, what it lowered is raised (each amount stays inside the limit of the stat on its new side), and an allergy
 * does nothing at all. Cast it again to start the time over. It is not found anywhere in the world: the only ways to
 * get it are the creative tab of this addon and the Random Scroll.
 */
@AutoSpellConfig
public class AmanojakuSpell extends AddonSpell {
    public AmanojakuSpell() {
        super("amanojaku", SpellRarity.EPIC, SchoolRegistry.ENDER_RESOURCE, 5, 60,
                CastType.INSTANT, 0, 50, 10, 1, 0);
    }

    public static int durationTicks(int spellLevel) {
        return (20 + 10 * spellLevel) * 20;
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(
                Component.translatable("ui.irons_spellbooks.effect_length", Utils.timeFromTicks(durationTicks(spellLevel), 1)),
                Component.translatable("ui.arcane_additions.amanojaku.effect"));
    }

    @Override
    public boolean checkPreCastConditions(Level level, int spellLevel, LivingEntity entity, MagicData data) {
        // the traits are only known to the server
        if (level.isClientSide || !(entity instanceof ServerPlayer sp)) return true;
        if (TraitHandler.hasTraits(sp)) return true;
        sp.displayClientMessage(Component.translatable("ui.arcane_additions.amanojaku.need").withStyle(ChatFormatting.RED), true);
        return false;
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource source, MagicData data) {
        if (caster instanceof ServerPlayer sp && level instanceof ServerLevel sl) {
            int ticks = durationTicks(spellLevel);
            TraitHandler.startFlip(sp, ticks);
            sl.sendParticles(ParticleTypes.REVERSE_PORTAL, sp.getX(), sp.getY() + 1.0, sp.getZ(), 40, 0.4, 0.8, 0.4, 0.15);
            sl.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.8F, 0.6F);
            sp.sendSystemMessage(Component.translatable("ui.arcane_additions.amanojaku.started", ticks / 20)
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
        }
        super.onCast(level, spellLevel, caster, source, data);
    }
}
