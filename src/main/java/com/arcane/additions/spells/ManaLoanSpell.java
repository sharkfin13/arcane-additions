package com.arcane.additions.spells;

import com.arcane.additions.ArcaneHandler;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.spells.*;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.capabilities.magic.TargetEntityCastData;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

import java.util.List;

/** Mana Loan: lend your mana to another player; it comes back with 30% interest, or they run dry. */
@AutoSpellConfig
public class ManaLoanSpell extends AddonSpell {
    private static final int DUE_TICKS = 600;
    private static final float INTEREST = 1.3f;

    public ManaLoanSpell() {
        super("mana_loan", SpellRarity.UNCOMMON, SchoolRegistry.NATURE_RESOURCE, 5, 60,
                CastType.INSTANT, 0, 10, 0, 40, 10);
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(
                Component.translatable("ui.arcane_additions.loan_amount", Utils.stringTruncation(getSpellPower(spellLevel, caster), 0)),
                Component.translatable("ui.irons_spellbooks.effect_length", Utils.timeFromTicks(DUE_TICKS, 1)));
    }

    @Override
    public boolean checkPreCastConditions(Level level, int spellLevel, LivingEntity entity, MagicData data) {
        if (!Utils.preCastTargetHelper(level, entity, data, this, 24, .35f)) return false;
        if (data.getAdditionalCastData() instanceof TargetEntityCastData td && level instanceof ServerLevel sl) {
            LivingEntity target = td.getTarget(sl);
            return target instanceof ServerPlayer && target != entity
                    && !target.getPersistentData().contains(ArcaneHandler.LOAN_DUE);
        }
        return false;
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource source, MagicData data) {
        if (data.getAdditionalCastData() instanceof TargetEntityCastData td && level instanceof ServerLevel sl
                && caster instanceof ServerPlayer lender) {
            LivingEntity target = td.getTarget(sl);
            if (target instanceof ServerPlayer borrower) {
                MagicData lm = MagicData.getPlayerMagicData(lender);
                MagicData bm = MagicData.getPlayerMagicData(borrower);
                float max = (float) borrower.getAttributeValue(AttributeRegistry.MAX_MANA.get());
                float given = Math.min(getSpellPower(spellLevel, caster), Math.min(lm.getMana(), max - bm.getMana()));
                if (given > 0) {
                    lm.setMana(lm.getMana() - given);
                    bm.setMana(bm.getMana() + given);
                    var t = borrower.getPersistentData();
                    t.putLong(ArcaneHandler.LOAN_DUE, level.getGameTime() + DUE_TICKS);
                    t.putFloat(ArcaneHandler.LOAN_OWED, given * INTEREST);
                    t.putString(ArcaneHandler.LOAN_LENDER, lender.getUUID().toString());
                    ArcaneHandler.syncMana(lender);
                    ArcaneHandler.syncMana(borrower);
                    sl.sendParticles(ParticleTypes.ENCHANT, borrower.getX(), borrower.getY() + 1.2, borrower.getZ(), 30, 0.4, 0.6, 0.4, 0.5);
                }
            }
        }
        super.onCast(level, spellLevel, caster, source, data);
    }
}
