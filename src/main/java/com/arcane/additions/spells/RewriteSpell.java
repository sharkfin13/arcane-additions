package com.arcane.additions.spells;

import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.spells.AutoSpellConfig;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.CastType;
import io.redspace.ironsspellbooks.api.spells.SpellRarity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Rewrite: the enchanted book you hold (the off hand first, then the main hand) forgets what it held and gets 1 to 5
 * completely random enchantments instead: any enchantment of the game or of other mods (curses and treasure ones too),
 * at a random level from 1 up to the enchantment's own maximum, whatever they exclude each other.
 */
@AutoSpellConfig
public class RewriteSpell extends AddonSpell {
    /** At most this many enchantments, and no level above this one, whatever a mod allows. */
    private static final int MAX_ENCHANTS = 5;
    private static final int LEVEL_CAP = 10;

    public RewriteSpell() {
        super("rewrite", SpellRarity.RARE, SchoolRegistry.ENDER_RESOURCE, 1, 40,
                CastType.INSTANT, 0, 60, 0, 1, 0);
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(Component.translatable("ui.arcane_additions.rewrite.info"),
                Component.translatable("ui.arcane_additions.rewrite.random", MAX_ENCHANTS));
    }

    /** The enchanted book in the off hand, else the one in the main hand (empty when there is none). */
    private static ItemStack findBook(LivingEntity e) {
        ItemStack off = e.getItemInHand(InteractionHand.OFF_HAND);
        if (off.is(Items.ENCHANTED_BOOK)) return off;
        ItemStack main = e.getItemInHand(InteractionHand.MAIN_HAND);
        return main.is(Items.ENCHANTED_BOOK) ? main : ItemStack.EMPTY;
    }

    @Override
    public boolean checkPreCastConditions(Level level, int spellLevel, LivingEntity entity, MagicData data) {
        if (!findBook(entity).isEmpty()) return true;
        if (!level.isClientSide && entity instanceof ServerPlayer sp) {
            sp.displayClientMessage(Component.translatable("ui.arcane_additions.rewrite.need").withStyle(ChatFormatting.RED), true);
        }
        return false;
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource source, MagicData data) {
        ItemStack book = findBook(caster);
        if (!level.isClientSide && !book.isEmpty()) {
            RandomSource rnd = caster.getRandom();
            List<Enchantment> all = new ArrayList<>(ForgeRegistries.ENCHANTMENTS.getValues());
            Collections.shuffle(all, new java.util.Random(rnd.nextLong()));
            int count = Math.min(all.size(), 1 + rnd.nextInt(MAX_ENCHANTS));
            book.removeTagKey("StoredEnchantments");
            List<Component> lines = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                Enchantment ench = all.get(i);
                int top = Math.max(1, Math.min(LEVEL_CAP, ench.getMaxLevel()));
                int lvl = 1 + rnd.nextInt(top);
                EnchantedBookItem.addEnchantment(book, new EnchantmentInstance(ench, lvl));
                lines.add(ench.getFullname(lvl));
            }
            if (caster instanceof ServerPlayer sp) {
                sp.sendSystemMessage(Component.translatable("ui.arcane_additions.rewrite.done", count).withStyle(ChatFormatting.GOLD));
                for (Component line : lines) {
                    sp.sendSystemMessage(Component.literal("  - ").withStyle(ChatFormatting.YELLOW).append(line));
                }
            }
            if (level instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.ENCHANT, caster.getX(), caster.getY() + 1.2, caster.getZ(), 60, 0.5, 0.6, 0.5, 0.8);
                sl.playSound(null, caster.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 1F, 1F);
            }
        }
        super.onCast(level, spellLevel, caster, source, data);
    }
}
