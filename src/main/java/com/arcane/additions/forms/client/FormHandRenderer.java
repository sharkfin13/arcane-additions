package com.arcane.additions.forms.client;

import com.arcane.additions.ArcaneAdditions;
import com.arcane.additions.forms.FormClientData;
import com.arcane.additions.forms.FormState;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderArmEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** The hands you see in first person: the stone arm of the Golem and the sleeve and glove of the Witch. */
@Mod.EventBusSubscriber(modid = ArcaneAdditions.MODID, value = Dist.CLIENT)
public class FormHandRenderer {
    @SubscribeEvent
    public static void onArm(RenderArmEvent e) {
        AbstractClientPlayer p = e.getPlayer();
        int form = FormClientData.get(p.getUUID());
        if (form != FormState.GOLEM && form != FormState.WITCH) return;
        e.setCanceled(true);

        FormModel m = FormRenderer.modelFor(form);
        boolean right = e.getArm() == HumanoidArm.RIGHT;
        ModelPart arm = right ? m.rightArm : m.leftArm;
        // where vanilla puts the arm of the player model; the arm is turned straight down like vanilla does
        float sx = right ? -5F : 5F;
        float ox = arm.x, oy = arm.y, oz = arm.z, orx = arm.xRot, ory = arm.yRot, orz = arm.zRot;
        arm.x = sx;
        arm.y = 2F;
        arm.z = 0F;
        arm.xRot = 0F;
        arm.yRot = 0F;
        arm.zRot = 0F;

        PoseStack ps = e.getPoseStack();
        MultiBufferSource buffers = e.getMultiBufferSource();
        int light = e.getPackedLight();
        // the Golem's arm is huge: drawn smaller so that it does not fill the screen
        float scale = form == FormState.GOLEM ? 0.55F : 0.8F;
        ps.pushPose();
        ps.translate(sx / 16F, 2F / 16F, 0F);
        ps.scale(scale, scale, scale);
        ps.translate(-sx / 16F, -2F / 16F, 0F);
        arm.render(ps, buffers.getBuffer(RenderType.entityCutoutNoCull(FormRenderer.texture(form))), light, OverlayTexture.NO_OVERLAY);
        arm.render(ps, buffers.getBuffer(RenderType.eyes(FormRenderer.glow(form))), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        ps.popPose();

        arm.x = ox;
        arm.y = oy;
        arm.z = oz;
        arm.xRot = orx;
        arm.yRot = ory;
        arm.zRot = orz;
    }
}
