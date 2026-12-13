package com.arcane.additions;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ComputeFovModifierEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * The parts of the traits that are only seen on the client: the field of view and the height of the model. (The
 * hitbox is in FormSizeHandler, the mining speed in TraitHandler.)
 */
@Mod.EventBusSubscriber(modid = ArcaneAdditions.MODID, value = Dist.CLIENT)
public class TraitClient {
    /** The pose stack that was scaled for the player being drawn (so that the scale is taken off again after it). */
    private static PoseStack scaled;

    @SubscribeEvent
    public static void onFov(ComputeFovModifierEvent e) {
        float v = (float) AddonAttributes.value(e.getPlayer(), AddonAttributes.VISION);
        if (v != 1F) {
            e.setNewFovModifier(e.getNewFovModifier() * v);
        }
    }

    /**
     * Scales the vanilla player model. It runs last and ignores cancelled events, so when the form renderer has taken
     * over a player (it draws its own model, scaled by itself) nothing happens here.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPre(RenderPlayerEvent.Pre e) {
        float s = AddonAttributes.size(e.getEntity());
        if (Math.abs(s - 1F) < 0.001F) return;
        PoseStack ps = e.getPoseStack();
        ps.pushPose();
        ps.scale(s, s, s);
        scaled = ps;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPost(RenderPlayerEvent.Post e) {
        if (scaled != null && scaled == e.getPoseStack()) {
            scaled.popPose();
            scaled = null;
        }
    }

    /** The height multiplier for the form renderer. */
    public static float sizeOf(Player p) {
        return AddonAttributes.size(p);
    }
}
