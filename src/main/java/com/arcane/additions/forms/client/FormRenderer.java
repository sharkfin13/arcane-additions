package com.arcane.additions.forms.client;

import com.arcane.additions.ArcaneAdditions;
import com.arcane.additions.forms.FormClientData;
import com.arcane.additions.forms.FormState;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Replaces the look of a player who is in a form: the normal player model is not drawn, the form model is. Items in
 * hand, armor and the name tag of the vanilla renderer are not drawn while the form is active.
 */
@Mod.EventBusSubscriber(modid = ArcaneAdditions.MODID, value = Dist.CLIENT)
public class FormRenderer {
    private static final ResourceLocation GOLEM_TEX = new ResourceLocation(ArcaneAdditions.MODID, "textures/entity/form_golem.png");
    private static final ResourceLocation GOLEM_GLOW = new ResourceLocation(ArcaneAdditions.MODID, "textures/entity/form_golem_glow.png");
    private static final ResourceLocation WITCH_TEX = new ResourceLocation(ArcaneAdditions.MODID, "textures/entity/form_witch.png");
    private static final ResourceLocation WITCH_GLOW = new ResourceLocation(ArcaneAdditions.MODID, "textures/entity/form_witch_glow.png");

    private static FormModel golem;
    private static FormModel witch;

    private static FormModel model(int form) {
        if (golem == null) {
            var set = Minecraft.getInstance().getEntityModels();
            golem = new FormModel(set.bakeLayer(FormLayers.GOLEM));
            witch = new FormModel(set.bakeLayer(FormLayers.WITCH));
        }
        return form == FormState.GOLEM ? golem : witch;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRender(RenderPlayerEvent.Pre e) {
        Player p = e.getEntity();
        int form = FormClientData.get(p.getUUID());
        if (form == FormState.NONE || p.isSpectator() || p.isInvisible()) return;
        // poses the form model does not have: let the vanilla model be drawn
        if (p.isFallFlying() || p.isSwimming() || p.isVisuallyCrawling() || p.isSleeping()) return;
        e.setCanceled(true);

        float pt = e.getPartialTick();
        PoseStack ps = e.getPoseStack();
        MultiBufferSource buffers = e.getMultiBufferSource();
        FormModel m = model(form);

        float bodyYaw = Mth.rotLerp(pt, p.yBodyRotO, p.yBodyRot);
        float headYaw = Mth.rotLerp(pt, p.yHeadRotO, p.yHeadRot);
        float netHeadYaw = Mth.wrapDegrees(headYaw - bodyYaw);
        float pitch = Mth.lerp(pt, p.xRotO, p.getXRot());
        float age = p.tickCount + pt;

        double dx = p.getX() - p.xo;
        double dz = p.getZ() - p.zo;
        float limbAmount = p.isPassenger() ? 0F : Math.min(1F, (float) Math.sqrt(dx * dx + dz * dz) * 4F);
        float limbSwing = Mth.lerp(pt, p.walkDistO, p.walkDist) * 6.67F;

        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(180F - bodyYaw));
        if (p.deathTime > 0) {
            float f = Mth.sqrt(Math.min(1F, (p.deathTime + pt - 1F) / 20F * 1.6F));
            ps.mulPose(Axis.ZP.rotationDegrees(f * 90F));
        }
        ps.scale(-1F, -1F, 1F);
        ps.translate(0F, -1.501F, 0F);

        m.pose(p, limbSwing, limbAmount, age, netHeadYaw, pitch, pt);
        int light = e.getPackedLight();
        int overlay = LivingEntityRenderer.getOverlayCoords(p, 0F);
        ResourceLocation tex = form == FormState.GOLEM ? GOLEM_TEX : WITCH_TEX;
        ResourceLocation glow = form == FormState.GOLEM ? GOLEM_GLOW : WITCH_GLOW;
        VertexConsumer base = buffers.getBuffer(RenderType.entityCutoutNoCull(tex));
        m.renderToBuffer(ps, base, light, overlay, 1F, 1F, 1F, 1F);
        VertexConsumer lit = buffers.getBuffer(RenderType.eyes(glow));
        m.renderToBuffer(ps, lit, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 1F, 1F, 1F, 1F);
        ps.popPose();
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut e) {
        FormClientData.clear();
    }
}
