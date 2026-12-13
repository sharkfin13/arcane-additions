package com.arcane.additions;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.EntityAttributeModificationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Attributes of the addon that the traits change. They are synced to the client (the height, the field of view and the
 * mining speed are used on both sides). Each one is a multiplier whose normal value is 1.
 */
@Mod.EventBusSubscriber(modid = ArcaneAdditions.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public class AddonAttributes {
    private static final DeferredRegister<Attribute> ATTRIBUTES =
            DeferredRegister.create(ForgeRegistries.ATTRIBUTES, ArcaneAdditions.MODID);

    /** Height of the player (hitbox, eyes and model). */
    public static final RegistryObject<Attribute> SIZE = ATTRIBUTES.register("size",
            () -> new RangedAttribute("attribute.arcane_additions.size", 1.0D, 0.25D, 4.0D).setSyncable(true));
    /** Speed of breaking blocks. */
    public static final RegistryObject<Attribute> MINING = ATTRIBUTES.register("mining_speed",
            () -> new RangedAttribute("attribute.arcane_additions.mining_speed", 1.0D, 0.0D, 16.0D).setSyncable(true));
    /** Field of view (how much of the world is seen). */
    public static final RegistryObject<Attribute> VISION = ATTRIBUTES.register("vision",
            () -> new RangedAttribute("attribute.arcane_additions.vision", 1.0D, 0.25D, 2.0D).setSyncable(true));

    public static void register(IEventBus bus) {
        ATTRIBUTES.register(bus);
    }

    @SubscribeEvent
    public static void onAttributes(EntityAttributeModificationEvent e) {
        e.add(EntityType.PLAYER, SIZE.get());
        e.add(EntityType.PLAYER, MINING.get());
        e.add(EntityType.PLAYER, VISION.get());
    }

    /** The value of one of these attributes for the player (1 when it is not there yet). */
    public static double value(Player p, RegistryObject<Attribute> attribute) {
        try {
            AttributeInstance inst = p.getAttribute(attribute.get());
            return inst == null ? 1.0D : inst.getValue();
        } catch (RuntimeException e) {
            return 1.0D; // the player is still being built
        }
    }

    /** The height multiplier of the player, kept in a sane range. */
    public static float size(Player p) {
        return (float) Math.max(0.25D, Math.min(4.0D, value(p, SIZE)));
    }
}
