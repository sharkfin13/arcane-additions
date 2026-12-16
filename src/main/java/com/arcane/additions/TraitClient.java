package com.arcane.additions;

import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ComputeFovModifierEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import virtuoel.pehkui.api.ScaleTypes;

/**
 * The parts of the traits that are only seen on the client: the field of view and the height of the form model.
 * (The size itself is set through Pehkui in FormSizeHandler, the mining speed is in TraitHandler.)
 */
@Mod.EventBusSubscriber(modid = ArcaneAdditions.MODID, value = Dist.CLIENT)
public class TraitClient {
    @SubscribeEvent
    public static void onFov(ComputeFovModifierEvent e) {
        float v = (float) AddonAttributes.value(e.getPlayer(), AddonAttributes.VISION);
        if (v != 1F) {
            e.setNewFovModifier(e.getNewFovModifier() * v);
        }
    }

    /** The size of the player (Pehkui's base scale, the height trait), for the form renderer. */
    public static float sizeOf(Player p, float partial) {
        return ScaleTypes.BASE.getScaleData(p).getScale(partial);
    }
}
