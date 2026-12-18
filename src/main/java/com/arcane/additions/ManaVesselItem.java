package com.arcane.additions;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The Mana Vessel: it keeps up to 500 mana. How it fills and empties is done in {@link ManaVesselHandler}: a tenth of
 * all the mana you recover goes into it, and when you cast a spell your own mana is used first and the vessel only pays
 * what your own mana cannot.
 */
public class ManaVesselItem extends Item {
    public static final float MAX = 500F;
    private static final String KEY = "aa_mana";

    public ManaVesselItem() {
        super(new Item.Properties().stacksTo(1));
    }

    public static float stored(ItemStack stack) {
        CompoundTag t = stack.getTag();
        return t == null ? 0F : Mth.clamp(t.getFloat(KEY), 0F, MAX);
    }

    public static void setStored(ItemStack stack, float value) {
        float v = Mth.clamp(value, 0F, MAX);
        if (v <= 0F) {
            CompoundTag t = stack.getTag();
            if (t != null) {
                t.remove(KEY);
                if (t.isEmpty()) stack.setTag(null);
            }
        } else {
            stack.getOrCreateTag().putFloat(KEY, v);
        }
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return stored(stack) > 0F;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13F * stored(stack) / MAX);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0x4FA3FF;
    }

    /** The stored amount changes all the time; that must not make the held item bob. */
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("ui.arcane_additions.vessel.stored", Math.round(stored(stack)), Math.round(MAX))
                .withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("ui.arcane_additions.vessel.fill").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("ui.arcane_additions.vessel.use").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("ui.arcane_additions.vessel.note").withStyle(ChatFormatting.DARK_GRAY));
    }
}
