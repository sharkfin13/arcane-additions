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
 * Memory Bookmark: puts a bookmark in the page of your worst trait and closes the book. For a while the trait with the
 * heaviest debuff (its buff too) does nothing; when the time is up the page opens again (see TraitHandler.sealWorst).
 */
@AutoSpellConfig
public class MemoryBookmarkSpell extends AddonSpell {
    public MemoryBookmarkSpell() {
        super("memory_bookmark", SpellRarity.RARE, SchoolRegistry.ENDER_RESOURCE, 5, 45,
                CastType.INSTANT, 0, 50, 10, 1, 0);
    }

    public static int durationTicks(int spellLevel) {
        return (20 + 10 * spellLevel) * 20;
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(
                Component.translatable("ui.irons_spellbooks.effect_length", Utils.timeFromTicks(durationTicks(spellLevel), 1)),
                Component.translatable("ui.arcane_additions.bookmark.effect"));
    }

    @Override
    public boolean checkPreCastConditions(Level level, int spellLevel, LivingEntity entity, MagicData data) {
        // the traits are only known to the server
        if (level.isClientSide || !(entity instanceof ServerPlayer sp)) return true;
        if (TraitHandler.canSeal(sp)) return true;
        sp.displayClientMessage(Component.translatable("ui.arcane_additions.bookmark.need").withStyle(ChatFormatting.RED), true);
        return false;
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource source, MagicData data) {
        if (caster instanceof ServerPlayer sp && level instanceof ServerLevel sl) {
            int ticks = durationTicks(spellLevel);
            String what = TraitHandler.sealWorst(sp, ticks);
            if (what != null) {
                sl.sendParticles(ParticleTypes.ENCHANT, sp.getX(), sp.getY() + 1.2, sp.getZ(), 40, 0.5, 0.6, 0.5, 0.6);
                sl.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0F, 0.8F);
                sp.sendSystemMessage(Component.translatable("ui.arcane_additions.bookmark.started", ticks / 20, what)
                        .withStyle(ChatFormatting.LIGHT_PURPLE));
            }
        }
        super.onCast(level, spellLevel, caster, source, data);
    }
}
