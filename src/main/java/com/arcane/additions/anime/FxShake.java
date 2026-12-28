package com.arcane.additions.anime;

import com.arcane.additions.ArcaneAdditions;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** The screen shakes when a big jutsu lands nearby. Follows the game's "distortion effects" setting. */
@Mod.EventBusSubscriber(modid = ArcaneAdditions.MODID, value = Dist.CLIENT)
public final class FxShake {
    private static float power = 0;
    private static long last = 0;

    private FxShake() {}

    static void feel(FxEntity e, float age) {
        float strength = switch (e.kind()) {
            case "dome" -> Math.min(3F, e.size() * 0.35F);
            case "kirin" -> 2F;
            case "rasenburst" -> Math.min(2.5F, e.size() * 1.6F);
            case "shurikenstorm" -> 2.5F;
            case "bijuustorm" -> 3.5F;
            case "vortex", "crater" -> Math.min(2F, e.size() * 0.3F);
            case "rashomon", "beasts", "forest" -> 1F;
            default -> 0F;
        };
        var p = Minecraft.getInstance().player;
        // the Rasenshuriken shakes again when its dome finally bursts
        boolean lastBurst = e.kind().endsWith("storm") && age >= 58 && age <= 64;
        if (strength <= 0 || age > 8 && !lastBurst || p == null) return;
        float near = 1F - Mth.sqrt((float) p.distanceToSqr(e)) / 32F;
        if (near <= 0) return;
        decay();
        power = Math.max(power, strength * near);
    }

    private static void decay() {
        long now = System.currentTimeMillis();
        power = Math.max(0F, power - (now - last) / 1000F * 4F);
        last = now;
    }

    @SubscribeEvent
    public static void onCamera(ViewportEvent.ComputeCameraAngles ev) {
        if (power <= 0) return;
        decay();
        float scale = Minecraft.getInstance().options.screenEffectScale().get().floatValue();
        float t = (System.currentTimeMillis() % 100000L) / 1000F;
        ev.setPitch(ev.getPitch() + Mth.sin(t * 71F) * power * scale);
        ev.setYaw(ev.getYaw() + Mth.sin(t * 53F) * power * scale * 0.6F);
        ev.setRoll(ev.getRoll() + Mth.sin(t * 89F) * power * scale);
    }
}
