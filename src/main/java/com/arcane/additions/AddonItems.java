package com.arcane.additions;

import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.List;

public class AddonItems {
    private static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, ArcaneAdditions.MODID);

    /** Spell and level are both random. */
    public static final RegistryObject<Item> RANDOM_SCROLL = ITEMS.register("random_scroll", () -> new RandomScrollItem(0));

    /** Random spell at a fixed level (Lv.1 to Lv.5). */
    public static final List<RegistryObject<Item>> LEVEL_SCROLLS = new ArrayList<>();

    /** Dropped by the Labyrinth Minotaur: raw meat (a bit more filling than beef) and the cooked meat (a lot more). */
    public static final RegistryObject<Item> MINOTAUR_MEAT = ITEMS.register("minotaur_meat", () -> new Item(
            new Item.Properties().food(new FoodProperties.Builder().nutrition(4).saturationMod(0.3F).meat().build())));
    public static final RegistryObject<Item> COOKED_MINOTAUR_MEAT = ITEMS.register("cooked_minotaur_meat", () -> new Item(
            new Item.Properties().food(new FoodProperties.Builder().nutrition(10).saturationMod(0.9F).meat().build())));

    /** Keeps up to 500 mana (dropped by the Sorceress, see ManaVesselHandler). */
    public static final RegistryObject<Item> MANA_VESSEL = ITEMS.register("mana_vessel", ManaVesselItem::new);

    /** Shows how to change the traits (the combinations). */
    public static final RegistryObject<Item> TRAIT_BOOK = ITEMS.register("trait_book", TraitBookItem::new);

    /** Trades two traits for one picked from three (紙の神の髪). */
    public static final RegistryObject<Item> PAPER_GOD_HAIR = ITEMS.register("paper_god_hair", PaperGodHairItem::new);

    static {
        for (int lv = 1; lv <= 5; lv++) {
            final int level = lv;
            LEVEL_SCROLLS.add(ITEMS.register("random_scroll_lv" + lv, () -> new RandomScrollItem(level)));
        }
    }

    public static void register(IEventBus bus) {
        ITEMS.register(bus);
    }
}
