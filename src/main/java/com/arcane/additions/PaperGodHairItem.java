package com.arcane.additions;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/** The Paper God's Hair: trade two of your traits for one picked from three (see PaperGodMenu). */
public class PaperGodHairItem extends Item {
    public PaperGodHairItem() {
        super(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.translatableWithFallback("item.arcane_additions.paper_god_hair", "紙の神の髪");
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("右クリック: 体質を2つ消して、3つの中から1つ選んで付ける").withStyle(ChatFormatting.GRAY));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer p) {
            if (TraitHandler.traitCount(p) < 2) {
                p.displayClientMessage(Component.literal("体質が2つ以上ないと使えません。").withStyle(ChatFormatting.RED), true);
                return InteractionResultHolder.fail(stack);
            }
            p.openMenu(new SimpleMenuProvider((id, inventory, who) -> new PaperGodMenu(id, inventory, p, hand),
                    Component.literal("消す体質を2つ、付ける体質を1つ")));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
