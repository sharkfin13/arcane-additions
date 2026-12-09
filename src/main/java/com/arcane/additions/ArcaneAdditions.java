package com.arcane.additions;

import com.arcane.additions.spells.AddonSpells;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(ArcaneAdditions.MODID)
public class ArcaneAdditions {
    public static final String MODID = "arcane_additions";

    public ArcaneAdditions() {
        AddonSpells.register(FMLJavaModLoadingContext.get().getModEventBus());
    }
}
