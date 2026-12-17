package com.arcane.additions.spells;

import com.arcane.additions.ArcaneAdditions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Silences every sound that starts inside a zone, and every sound at all that you would hear while you stand inside a
 * zone. Music and sounds that have no place in the world (menu clicks) are left alone.
 */
@Mod.EventBusSubscriber(modid = ArcaneAdditions.MODID, value = Dist.CLIENT)
public class SoundlessVeilClient {
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onSound(PlaySoundEvent e) {
        SoundInstance s = e.getSound();
        if (s == null || s.isRelative()) return;
        SoundSource src = s.getSource();
        if (src == SoundSource.MUSIC || src == SoundSource.MASTER) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        String dim = mc.level.dimension().location().toString();
        boolean quiet = SoundlessVeilClientData.inside(dim, s.getX(), s.getY(), s.getZ());
        Player p = mc.player;
        if (!quiet && p != null) quiet = SoundlessVeilClientData.insideFixed(dim, p.getX(), p.getEyeY(), p.getZ());
        if (quiet) e.setSound(null);
    }
}
