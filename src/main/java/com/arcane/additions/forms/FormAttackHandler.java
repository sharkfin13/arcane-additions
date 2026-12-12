package com.arcane.additions.forms;

import com.arcane.additions.ArcaneAdditions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Tells the clients that a form player hit something, so that the attack motion plays even when the swing is hidden. */
@Mod.EventBusSubscriber(modid = ArcaneAdditions.MODID)
public class FormAttackHandler {
    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void onHurt(LivingHurtEvent e) {
        if (e.getSource().getEntity() instanceof ServerPlayer p && FormState.current(p) != FormState.NONE) {
            FormNet.attack(p);
        }
    }
}
