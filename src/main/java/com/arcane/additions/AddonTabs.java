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

    public static final RegistryObject<CreativeModeTab> HERO = animeTab("hero", "blast");
    public static final RegistryObject<CreativeModeTab> RAILGUN = animeTab("railgun", "railgun");
    public static final RegistryObject<CreativeModeTab> KAMICHI = animeTab("kamichi", "blood_lance");
    public static final RegistryObject<CreativeModeTab> NARUTO = animeTab("naruto", "rasengan");

    /** One creative tab per anime. The icon is a scroll of one spell of that anime. */
    private static RegistryObject<CreativeModeTab> animeTab(String name, String iconSpell) {
        return TABS.register(name, () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.arcane_additions." + name))
                .icon(() -> {
                    ItemStack stack = new ItemStack(ItemRegistry.SCROLL.get());
                    AbstractSpell spell = AddonSpells.byId(iconSpell);
                    if (spell != null) ISpellContainer.createScrollContainer(spell, 1, stack).save(stack);
                    return stack;
                })
                .build());
    }

    private static CreativeModeTab tabOf(String group) {
        return switch (group) {
            case "hero" -> HERO.get();
            case "railgun" -> RAILGUN.get();
            case "kamichi" -> KAMICHI.get();
            case "naruto" -> NARUTO.get();
            default -> SCROLLS.get();
        };
    }

    public static void register(IEventBus bus) {
        TABS.register(bus);
        bus.addListener(AddonTabs::fill);
    }

    private static void fill(BuildCreativeModeTabContentsEvent event) {
        // The spawn eggs are added to the vanilla Spawn Eggs tab by Forge itself; adding them again there
        // makes the creative inventory throw "same item stack twice" and refuse to open.
        CreativeModeTab current = event.getTab();
        if (current == HERO.get() || current == RAILGUN.get() || current == KAMICHI.get() || current == NARUTO.get()) {
            fillAnime(event, current);
            return;
        }
        if (current != SCROLLS.get()) return;
        event.accept(AddonEntities.MINOTAUR_EGG.get());
        event.accept(AddonEntities.DRAGERION_EGG.get());
        event.accept(AddonEntities.PIG_BOB_EGG.get());
        event.accept(AddonEntities.MUSCLE_EGG.get());
        event.accept(AddonEntities.MOSS_GUARDIAN_EGG.get());
        event.accept(AddonEntities.AMETHYST_WITCH_EGG.get());
        event.accept(AddonItems.MINOTAUR_MEAT.get());
        event.accept(AddonItems.COOKED_MINOTAUR_MEAT.get());
        event.accept(AddonItems.TRAIT_BOOK.get());
        event.accept(AddonItems.PAPER_GOD_HAIR.get());
        event.accept(AddonItems.MANA_VESSEL.get());
        event.accept(AddonItems.RANDOM_SCROLL.get());
        for (RegistryObject<Item> lvScroll : AddonItems.LEVEL_SCROLLS) {
            event.accept(lvScroll.get());
        }
        addScrolls(event, SCROLLS.get());
    }

    private static void fillAnime(BuildCreativeModeTabContentsEvent event, CreativeModeTab tab) {
        addScrolls(event, tab);
    }

    /** Adds a scroll of every level of every spell whose group matches this tab. */
    private static void addScrolls(BuildCreativeModeTabContentsEvent event, CreativeModeTab tab) {
        for (RegistryObject<AbstractSpell> entry : AddonSpells.all()) {
            AbstractSpell spell = entry.get();
            if (!spell.isEnabled()) continue;
            if (tabOf(AddonSpells.group(spell)) != tab) continue;
            for (int level = spell.getMinLevel(); level <= spell.getMaxLevel(); level++) {
                ItemStack stack = new ItemStack(ItemRegistry.SCROLL.get());
                ISpellContainer.createScrollContainer(spell, level, stack).save(stack);
                event.accept(stack);
            }
        }
    }
}
