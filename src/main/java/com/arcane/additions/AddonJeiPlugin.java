package com.arcane.additions;

import io.redspace.ironsspellbooks.jei.ArcaneAnvilRecipe;
import io.redspace.ironsspellbooks.jei.ArcaneAnvilRecipeCategory;
import io.redspace.ironsspellbooks.registries.ItemRegistry;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * JEI display: the scroll upgrades appear in Iron's Spells' own Arcane Anvil page,
 * and the Random Scrolls get an info page that explains how to get and upgrade them.
 */
@JeiPlugin
public class AddonJeiPlugin implements IModPlugin {

    @Override
    public ResourceLocation getPluginUid() {
        return new ResourceLocation(ArcaneAdditions.MODID, "jei_plugin");
    }

    /** One line of the Arcane Anvil page: scroll + ink = upgraded scroll. */
    private static final class ScrollUpgradeRecipe extends ArcaneAnvilRecipe {
        private final ItemStack left;
        private final ItemStack ink;
        private final ItemStack out;

        ScrollUpgradeRecipe(ItemStack left, ItemStack ink, ItemStack out) {
            super(left, List.of(ink));
            this.left = left;
            this.ink = ink;
            this.out = out;
        }

        @Override
        public Tuple<List<ItemStack>, List<ItemStack>, List<ItemStack>> getRecipeItems() {
            return new Tuple<>(List.of(left), List.of(ink), List.of(out));
        }
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        Item[] inks = {
                ItemRegistry.INK_COMMON.get(), ItemRegistry.INK_UNCOMMON.get(), ItemRegistry.INK_RARE.get(),
                ItemRegistry.INK_EPIC.get(), ItemRegistry.INK_LEGENDARY.get()
        };
        List<ArcaneAnvilRecipe> recipes = new ArrayList<>();
        for (int lv = 1; lv <= 5; lv++) {
            Item base = lv == 1 ? AddonItems.RANDOM_SCROLL.get() : AddonItems.LEVEL_SCROLLS.get(lv - 2).get();
            Item result = AddonItems.LEVEL_SCROLLS.get(lv - 1).get();
            recipes.add(new ScrollUpgradeRecipe(new ItemStack(base), new ItemStack(inks[lv - 1]), new ItemStack(result)));
        }
        registration.addRecipes(ArcaneAnvilRecipeCategory.ARCANE_ANVIL_RECIPE_RECIPE_TYPE, recipes);

        registration.addItemStackInfo(new ItemStack(AddonItems.RANDOM_SCROLL.get()),
                Component.translatable("item.arcane_additions.random_scroll.guide"));
        for (int lv = 1; lv <= 5; lv++) {
            registration.addItemStackInfo(new ItemStack(AddonItems.LEVEL_SCROLLS.get(lv - 1).get()),
                    Component.translatable("item.arcane_additions.random_scroll_lv.guide", lv));
        }
    }
}
