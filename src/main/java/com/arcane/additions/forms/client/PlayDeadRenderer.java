package com.arcane.additions.forms.client;

import com.arcane.additions.ArcaneAdditions;
import com.arcane.additions.forms.FormClientData;
import com.arcane.additions.spells.PlayDeadHandler;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Lays a player who plays dead on the ground, face up (the normal model is just tipped over). */
@Mod.EventBusSubscriber(modid = ArcaneAdditions.MODID, value = Dist.CLIENT)
public class PlayDeadRenderer {
    private static boolean active(Player p) {
        return FormClientData.get(p.getUUID()) == PlayDeadHandler.CODE;
    }

    // lowest priority: when the event is cancelled by anyone, nothing is pushed, so the pose stack stays balanced
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void pre(RenderPlayerEvent.Pre e) {
        if (e.isCanceled() || !active(e.getEntity())) return;
        Player p = e.getEntity();
        float bodyYaw = Mth.rotLerp(e.getPartialTick(), p.yBodyRotO, p.yBodyRot);
        float a = 180F - bodyYaw;
        PoseStack ps = e.getPoseStack();
        ps.pushPose();
        ps.translate(0.0, 0.15, 0.0);
        ps.mulPose(Axis.YP.rotationDegrees(a));
        ps.mulPose(Axis.XP.rotationDegrees(90F));
        ps.mulPose(Axis.YP.rotationDegrees(-a));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void post(RenderPlayerEvent.Post e) {
        if (!active(e.getEntity())) return;
        e.getPoseStack().popPose();
    }
}
