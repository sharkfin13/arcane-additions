package com.arcane.additions;

import com.arcane.additions.compat.EpicFightHooks;
import com.arcane.additions.compat.epicfight.EfClient;
import com.arcane.additions.compat.epicfight.EfCommon;
import com.arcane.additions.forms.FormNet;
import com.arcane.additions.mobs.AddonEntities;
import com.arcane.additions.spells.AddonSpells;
import com.arcane.additions.spells.SoundlessVeilNet;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(ArcaneAdditions.MODID)
public class ArcaneAdditions {
    public static final String MODID = "arcane_additions";

    public ArcaneAdditions() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        AddonAttributes.register(bus);
        AddonBlocks.register(bus);
        AddonItems.register(bus);
        AddonSpells.register(bus);
        AddonEntities.register(bus);
        AddonTabs.register(bus);
        SelfUpdater.start();
        FormNet.init();
        com.arcane.additions.anime.Morph.init();
        SoundlessVeilNet.init();
        com.arcane.additions.spells.WagerNet.init();
        if (EpicFightHooks.loaded()) { // finer skeleton and keyframe animations for the Minotaur
            EfCommon.init(bus);
            if (FMLEnvironment.dist == Dist.CLIENT) EfClient.init(bus);
        }
    }
}
