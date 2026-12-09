package com.arcane.additions;

import net.minecraft.world.item.Item;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class AddonItems {
    private static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, ArcaneAdditions.MODID);

    public static final RegistryObject<Item> RANDOM_SCROLL = ITEMS.register("random_scroll", RandomScrollItem::new);

    public static void register(IEventBus bus) {
        ITEMS.register(bus);
    }
}
