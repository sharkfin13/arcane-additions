package com.arcane.additions;

import net.minecraft.world.level.block.Block;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

/** This addon currently adds no blocks. */
public class AddonBlocks {
    private static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, ArcaneAdditions.MODID);

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
    }
}
