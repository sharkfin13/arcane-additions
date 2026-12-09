package com.arcane.additions;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class AddonBlocks {
    private static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, ArcaneAdditions.MODID);

    /** Crafted from 9 ancient debris. Used to upgrade a Lv.3 scroll to Lv.4 in an anvil. */
    public static final RegistryObject<Block> ANCIENT_RELIC_BLOCK = BLOCKS.register("ancient_relic_block", () ->
            new Block(Block.Properties.of()
                    .mapColor(MapColor.COLOR_BROWN)
                    .strength(30.0f, 1200.0f)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.ANCIENT_DEBRIS)));

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
    }
}
