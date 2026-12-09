package com.arcane.additions;

import net.minecraft.world.item.BlockItem;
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

    static {
        for (int lv = 1; lv <= 5; lv++) {
            final int level = lv;
            LEVEL_SCROLLS.add(ITEMS.register("random_scroll_lv" + lv, () -> new RandomScrollItem(level)));
        }
    }

    public static final RegistryObject<Item> ANCIENT_RELIC_BLOCK = ITEMS.register("ancient_relic_block", () ->
            new BlockItem(AddonBlocks.ANCIENT_RELIC_BLOCK.get(), new Item.Properties()));

    public static void register(IEventBus bus) {
        ITEMS.register(bus);
    }
}
