package com.arcane.additions;

import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.registries.ItemRegistry;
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
import net.minecraft.world.level.Level;

import java.util.List;

/** Right click: turns into a scroll of a random spell (from Iron's Spells or any addon that registers spells). */
public class RandomScrollItem extends Item {
    public RandomScrollItem() {
        super(new Item.Properties().stacksTo(16).rarity(Rarity.EPIC));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack self = player.getItemInHand(hand);
        if (level.isClientSide) {
            return InteractionResultHolder.success(self);
        }
        List<AbstractSpell> spells = SpellRegistry.getEnabledSpells().stream()
                .filter(s -> s != SpellRegistry.none())
                .toList();
        if (spells.isEmpty()) {
            return InteractionResultHolder.fail(self);
        }
        AbstractSpell spell = spells.get(level.random.nextInt(spells.size()));
        int min = spell.getMinLevel();
        int max = Math.max(min, spell.getMaxLevel());
        int spellLevel = min + level.random.nextInt(max - min + 1);

        ItemStack scroll = new ItemStack(ItemRegistry.SCROLL.get());
        ISpellContainer.createScrollContainer(spell, spellLevel, scroll).save(scroll);

        if (!player.getAbilities().instabuild) {
            self.shrink(1);
        }
        if (!player.getInventory().add(scroll)) {
            player.drop(scroll, false);
        }
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 1.0f, 1.0f);
        if (player instanceof ServerPlayer sp) {
            sp.displayClientMessage(Component.translatable("ui.arcane_additions.random_scroll_result",
                    spell.getDisplayName(player), spellLevel), true);
        }
        return InteractionResultHolder.consume(self);
    }
}
