package com.arcane.additions;

import com.arcane.additions.mobs.AddonEntities;
import com.arcane.additions.spells.AddonSpells;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.registries.ItemRegistry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/** A creative tab that holds the Random Scrolls and a scroll of every level of every spell from this addon. */
public class AddonTabs {
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ArcaneAdditions.MODID);

    public static final RegistryObject<CreativeModeTab> SCROLLS = TABS.register("scrolls", () ->
            CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.arcane_additions.scrolls"))
                    .icon(() -> new ItemStack(AddonItems.RANDOM_SCROLL.get()))
                    .build());

    public static void register(IEventBus bus) {
        TABS.register(bus);
        bus.addListener(AddonTabs::fill);
    }

    private static void fill(BuildCreativeModeTabContentsEvent event) {
        // The spawn eggs are added to the vanilla Spawn Eggs tab by Forge itself; adding them again there
        // makes the creative inventory throw "same item stack twice" and refuse to open.
        if (event.getTab() != SCROLLS.get()) return;
        event.accept(AddonEntities.MINOTAUR_EGG.get());
        event.accept(AddonEntities.MOSS_GUARDIAN_EGG.get());
        event.accept(AddonEntities.AMETHYST_WITCH_EGG.get());
        event.accept(AddonItems.MINOTAUR_MEAT.get());
        event.accept(AddonItems.COOKED_MINOTAUR_MEAT.get());
        event.accept(AddonItems.TRAIT_BOOK.get());
        event.accept(AddonItems.MANA_VESSEL.get());
        event.accept(AddonItems.RANDOM_SCROLL.get());
        for (RegistryObject<Item> lvScroll : AddonItems.LEVEL_SCROLLS) {
            event.accept(lvScroll.get());
        }
        for (RegistryObject<AbstractSpell> entry : AddonSpells.all()) {
            AbstractSpell spell = entry.get();
            if (!spell.isEnabled()) continue;
            for (int level = spell.getMinLevel(); level <= spell.getMaxLevel(); level++) {
                ItemStack stack = new ItemStack(ItemRegistry.SCROLL.get());
                ISpellContainer.createScrollContainer(spell, level, stack).save(stack);
                event.accept(stack);
            }
        }
    }
}
