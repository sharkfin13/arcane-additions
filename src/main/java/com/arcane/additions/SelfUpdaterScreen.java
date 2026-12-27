package com.arcane.additions;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Shows the result of the update check at the top left of the title screen. */
@Mod.EventBusSubscriber(modid = ArcaneAdditions.MODID, value = Dist.CLIENT)
public final class SelfUpdaterScreen {
    private SelfUpdaterScreen() {}

    @SubscribeEvent
    public static void onRender(ScreenEvent.Render.Post event) {
        String s = SelfUpdater.status;
        if (s != null && event.getScreen() instanceof TitleScreen) {
            event.getGuiGraphics().drawString(Minecraft.getInstance().font, s, 4, 4, 0xFFFF55);
        }
    }
}
