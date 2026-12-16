package com.arcane.additions;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** The Book of Traits: right click to read every way of changing your traits. */
public class TraitBookItem extends Item {
    public TraitBookItem() {
        super(new Item.Properties().stacksTo(1));
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.literal("体質の書");
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            player.sendSystemMessage(line("━━ 体質の書 ━━", ChatFormatting.GOLD));
            player.sendSystemMessage(line("効果(再生・弱体化)を受けた状態で食べると、体質が変わります。", ChatFormatting.GRAY));
            player.sendSystemMessage(line("効果は食べ始める前からかかっている必要があります(ポーション以外でも可)。", ChatFormatting.GRAY));
            player.sendSystemMessage(line("再生 + フグ: 体質1つの上がる%と下がる%がどちらも5上がる", ChatFormatting.GREEN));
            player.sendSystemMessage(line("弱体化 + 金リンゴ: 体質1つの上がる%と下がる%がどちらも5下がる", ChatFormatting.AQUA));
            player.sendSystemMessage(line("再生 + エンチャント金リンゴ: 体質1つのデメリット(下がる面・アレルギー)が消える", ChatFormatting.GREEN));
            player.sendSystemMessage(line("弱体化 + フグ: 体質1つのバフ(上がる面)が消える", ChatFormatting.AQUA));
            player.sendSystemMessage(line("再生 + 金のニンジン: 体質を1つ丸ごと消す(ランダム)", ChatFormatting.YELLOW));
            player.sendSystemMessage(line("再生と弱体化の両方 + 腐った肉・フグ・金リンゴを全部食べる: 新しい体質が1つ増える(数の上限なし。食べ始めに両方の効果が必要で、5分以内に3つとも)", ChatFormatting.LIGHT_PURPLE));
            player.sendSystemMessage(line("上がる%は25〜200、下がる%は50〜100(項目ごとの上限まで)です。これ以上変えられないときは何も起こりません。", ChatFormatting.GRAY));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    private static Component line(String text, ChatFormatting color) {
        return Component.literal(text).withStyle(color);
    }
}
