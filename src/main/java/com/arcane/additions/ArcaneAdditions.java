package com.arcane.additions;

import com.arcane.additions.mobs.AddonEntities;
import com.arcane.additions.spells.AddonSpells;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(ArcaneAdditions.MODID)
public class ArcaneAdditions {
    public static final String MODID = "arcane_additions";

    public ArcaneAdditions() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        AddonBlocks.register(bus);
        AddonItems.register(bus);
        AddonSpells.register(bus);
        AddonEntities.register(bus);
        AddonTabs.register(bus);
    }
}
