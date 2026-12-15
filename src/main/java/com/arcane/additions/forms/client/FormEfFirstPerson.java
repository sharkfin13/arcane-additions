package com.arcane.additions.forms.client;

import com.arcane.additions.ArcaneAdditions;
import com.arcane.additions.forms.FormClientData;
import com.arcane.additions.forms.FormState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.lang.reflect.Field;

/**
 * In Epic Fight's battle mode the mod draws the first-person view itself, with the model of the player (its own body
 * and arms), and cancels the normal hand rendering. That hides the arms of the Golem and the Witch. While the player
 * is transformed this class switches that option (Epic Fight's "animated first person model") off for the length of
 * the hand rendering, so that the normal hand rendering runs and FormHandRenderer can draw the arm of the form. The
 * option is put back afterwards, so the player's own setting is not changed.
 * Epic Fight's own hand handler runs at the highest priority too, and may run before the switch in RenderHandEvent. So
 * the switch is made for the whole frame (render tick start to end) while the player is transformed and looking
 * through their own eyes.
 */
@Mod.EventBusSubscriber(modid = ArcaneAdditions.MODID, value = Dist.CLIENT)
public class FormEfFirstPerson {
    private static Field option;
    private static boolean looked;
    private static boolean changed;
    private static boolean saved;
    private static boolean frameChanged;
    private static boolean frameSaved;

    private static Field option() {
        if (!looked) {
            looked = true;
            try {
                option = Class.forName("yesman.epicfight.config.ClientConfig").getField("enableAnimatedFirstPersonModel");
            } catch (Throwable t) {
                option = null;
            }
        }
        return option;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void frame(TickEvent.RenderTickEvent e) {
        Field f = option();
        if (f == null) return;
        if (e.phase == TickEvent.Phase.START) {
            frameChanged = false;
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer p = mc.player;
            if (p == null || !mc.options.getCameraType().isFirstPerson()) return;
            int form = FormClientData.get(p.getUUID());
            if (form != FormState.GOLEM && form != FormState.WITCH) return;
            try {
                frameSaved = f.getBoolean(null);
                if (frameSaved) {
                    f.setBoolean(null, false);
                    frameChanged = true;
                }
            } catch (Throwable t) {
                frameChanged = false;
            }
        } else if (frameChanged) {
            frameChanged = false;
            try {
                f.setBoolean(null, frameSaved);
            } catch (Throwable t) {
                // nothing to do
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void before(RenderHandEvent e) {
        changed = false;
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null) return;
        int form = FormClientData.get(p.getUUID());
        if (form != FormState.GOLEM && form != FormState.WITCH) return;
        Field f = option();
        if (f == null) return;
        try {
            saved = f.getBoolean(null);
            if (saved) {
                f.setBoolean(null, false);
                changed = true;
            }
        } catch (Throwable t) {
            changed = false;
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void after(RenderHandEvent e) {
        if (!changed) return;
        changed = false;
        Field f = option();
        if (f == null) return;
        try {
            f.setBoolean(null, saved);
        } catch (Throwable t) {
            // nothing to do
        }
    }
}
