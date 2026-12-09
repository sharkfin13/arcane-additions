package com.arcane.additions;

import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.api.spells.SpellData;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashSet;
import java.util.Set;

/** Adds a plain-language description of what each spell of this addon does to the tooltip of scrolls, spellbooks and so on. */
@Mod.EventBusSubscriber(modid = ArcaneAdditions.MODID, value = Dist.CLIENT)
public class SpellTooltipHandler {
    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent e) {
        ItemStack stack = e.getItemStack();
        if (!ISpellContainer.isSpellContainer(stack)) return;
        Set<String> done = new HashSet<>();
        for (SpellData data : ISpellContainer.get(stack).getActiveSpells()) {
            AbstractSpell spell = data.getSpell();
            if (spell == null) continue;
            ResourceLocation id = spell.getSpellResource();
            if (!ArcaneAdditions.MODID.equals(id.getNamespace()) || !done.add(id.getPath())) continue;
            e.getToolTip().add(Component.empty());
            e.getToolTip().add(Component.translatable("spell." + id.getNamespace() + "." + id.getPath() + ".desc")
                    .withStyle(ChatFormatting.GRAY));
        }
    }
}
