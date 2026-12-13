package com.arcane.additions;

import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.registries.ItemRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Right click: turns into a scroll of a random spell (from Iron's Spells or any addon that registers spells).
 * fixedLevel = 0: spell and level are both random.
 * fixedLevel = N: the spell is random, the level is always N (only spells that can reach level N are drawn).
 */
public class RandomScrollItem extends Item {
    private final int fixedLevel;

    public RandomScrollItem(int fixedLevel) {
        super(new Item.Properties().stacksTo(16).rarity(fixedLevel >= 4 || fixedLevel == 0 ? Rarity.EPIC : Rarity.RARE));
        this.fixedLevel = fixedLevel;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        if (fixedLevel == 0) {
            tooltip.add(Component.translatable("item.arcane_additions.random_scroll.desc").withStyle(ChatFormatting.GRAY));
        } else {
            tooltip.add(Component.translatable("item.arcane_additions.random_scroll_lv.desc", fixedLevel).withStyle(ChatFormatting.GRAY));
        }
        if (fixedLevel < 5) {
            tooltip.add(Component.translatable("item.arcane_additions.random_scroll.upgrade." + (fixedLevel + 1))
                    .withStyle(ChatFormatting.GOLD));
        } else {
            tooltip.add(Component.translatable("item.arcane_additions.random_scroll.upgrade.max").withStyle(ChatFormatting.GOLD));
        }
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack self = player.getItemInHand(hand);
        if (level.isClientSide) {
            return InteractionResultHolder.success(self);
        }
        List<AbstractSpell> spells = SpellRegistry.getEnabledSpells().stream()
                .filter(s -> s != SpellRegistry.none())
                .filter(s -> fixedLevel == 0 || (s.getMinLevel() <= fixedLevel && fixedLevel <= s.getMaxLevel()))
                .toList();
        if (spells.isEmpty()) {
            if (player instanceof ServerPlayer sp) {
                sp.displayClientMessage(Component.translatable("ui.arcane_additions.no_spell_for_level", fixedLevel), true);
            }
            return InteractionResultHolder.fail(self);
        }
        AbstractSpell spell = spells.get(level.random.nextInt(spells.size()));
        int spellLevel = fixedLevel;
        if (fixedLevel == 0) {
            int min = spell.getMinLevel();
            int max = Math.max(min, spell.getMaxLevel());
            spellLevel = min + level.random.nextInt(max - min + 1);
        }

        ItemStack scroll = new ItemStack(ItemRegistry.SCROLL.get());
        ISpellContainer.createScrollContainer(spell, spellLevel, scroll).save(scroll);

        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 1.0f, 1.0f);
        if (player instanceof ServerPlayer sp) {
            sp.displayClientMessage(Component.translatable("ui.arcane_additions.random_scroll_result",
                    spell.getDisplayName(player), spellLevel), true);
        }

        boolean creative = player.getAbilities().instabuild;
        if (!creative && self.getCount() == 1) {
            // This was the last one: hand the new scroll back in its place. (Putting it into the inventory instead
            // would land it in this very slot, and the game then empties the slot because the used stack is empty,
            // so the scroll would be announced but never arrive in survival.)
            return InteractionResultHolder.success(scroll);
        }
        if (!creative) {
            self.shrink(1);
        }
        if (!player.getInventory().add(scroll)) {
            player.drop(scroll, false);
        }
        return InteractionResultHolder.consume(self);
    }
}
