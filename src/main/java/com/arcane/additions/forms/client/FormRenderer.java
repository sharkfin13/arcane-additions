package com.arcane.additions.forms.client;

import com.arcane.additions.ArcaneAdditions;
import com.arcane.additions.TraitClient;
import com.arcane.additions.forms.FormAttackData;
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
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Replaces the look of a player who is in a form: the normal player model is not drawn, the form model is. The items
 * in the hands are drawn on the form's hands; armor and the name tag of the vanilla renderer are not drawn.
 */
@Mod.EventBusSubscriber(modid = ArcaneAdditions.MODID, value = Dist.CLIENT)
public class FormRenderer {
    private static final ResourceLocation GOLEM_TEX = new ResourceLocation(ArcaneAdditions.MODID, "textures/entity/form_golem.png");
    private static final ResourceLocation GOLEM_GLOW = new ResourceLocation(ArcaneAdditions.MODID, "textures/entity/form_golem_glow.png");
    private static final ResourceLocation WITCH_TEX = new ResourceLocation(ArcaneAdditions.MODID, "textures/entity/form_witch.png");
    private static final ResourceLocation WITCH_GLOW = new ResourceLocation(ArcaneAdditions.MODID, "textures/entity/form_witch_glow.png");

    /** How much the pose stack is scaled in the vertical direction at the moment (1 when nothing has scaled it). */
    private static float poseScale(PoseStack ps) {
        org.joml.Vector3f v = new org.joml.Vector3f(0F, 1F, 0F);
        ps.last().pose().transformDirection(v);
        float len = v.length();
        return Float.isNaN(len) || len < 0.05F ? 1F : len;
    }

    /** The Witch is drawn smaller than a player (the hitbox is 0.5 x 1.45 to match). */
    private static final float WITCH_SCALE = 0.78F;

    private static FormModel golem;
    private static FormModel witch;

    static FormModel modelFor(int form) {
        if (golem == null) {
            var set = Minecraft.getInstance().getEntityModels();
            golem = new FormModel(set.bakeLayer(FormLayers.GOLEM));
            witch = new FormModel(set.bakeLayer(FormLayers.WITCH));
        }
        return form == FormState.GOLEM ? golem : witch;
    }

    static ResourceLocation texture(int form) {
        return form == FormState.GOLEM ? GOLEM_TEX : WITCH_TEX;
    }

    static ResourceLocation glow(int form) {
        return form == FormState.GOLEM ? GOLEM_GLOW : WITCH_GLOW;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRender(RenderPlayerEvent.Pre e) {
        Player p = e.getEntity();
        int form = FormClientData.get(p.getUUID());
        // codes above the two forms belong to other effects (Play Dead) and are drawn by their own handlers
        if (form == FormState.NONE || form > FormState.WITCH || p.isSpectator() || p.isInvisible()) return;
        FormAttackData.observe(p);
        // poses the form model does not have: let the vanilla model be drawn
        if (p.isFallFlying() || p.isSwimming() || p.isVisuallyCrawling() || p.isSleeping()) return;
        e.setCanceled(true);

        float pt = e.getPartialTick();
        PoseStack ps = e.getPoseStack();
        MultiBufferSource buffers = e.getMultiBufferSource();
        FormModel m = modelFor(form);

        float bodyYaw = Mth.rotLerp(pt, p.yBodyRotO, p.yBodyRot);
        // Epic Fight's battle mode turns the model on its own (towards the target while attacking): follow it
        bodyYaw = FormEf.bodyYaw(p, pt, bodyYaw);
        float headYaw = Mth.rotLerp(pt, p.yHeadRotO, p.yHeadRot);
        float netHeadYaw = Mth.clamp(Mth.wrapDegrees(headYaw - bodyYaw), -75F, 75F);
        float pitch = Mth.lerp(pt, p.xRotO, p.getXRot());
        float age = p.tickCount + pt;

        double dx = p.getX() - p.xo;
        double dz = p.getZ() - p.zo;
        float limbAmount = p.isPassenger() ? 0F : Math.min(1F, (float) Math.sqrt(dx * dx + dz * dz) * 4F);
        float limbSwing = Mth.lerp(pt, p.walkDistO, p.walkDist) * 6.67F;

        ps.pushPose();
        // the height trait (1 = normal), scaled around the feet
        // Pehkui may already have scaled the pose stack of this player (depending on where it does it); only the
        // missing part is applied here, so the model is not scaled twice
        float traitScale = TraitClient.sizeOf(p, pt) / Math.max(0.05F, poseScale(ps));
        if (Math.abs(traitScale - 1F) >= 0.001F) {
            ps.scale(traitScale, traitScale, traitScale);
        }
        ps.mulPose(Axis.YP.rotationDegrees(180F - bodyYaw));
        if (p.deathTime > 0) {
            float f = Mth.sqrt(Math.min(1F, (p.deathTime + pt - 1F) / 20F * 1.6F));
            ps.mulPose(Axis.ZP.rotationDegrees(f * 90F));
        }
        ps.scale(-1F, -1F, 1F);
        if (form == FormState.WITCH) {
            // scaled before the move down to the feet, so the feet stay on the ground
            ps.scale(WITCH_SCALE, WITCH_SCALE, WITCH_SCALE);
        }
        ps.translate(0F, -1.501F, 0F);

        m.pose(p, limbSwing, limbAmount, age, netHeadYaw, pitch, pt);
        // movement of the whole model around its feet (the punches of Epic Fight's battle mode): a step forward, then
        // a turn and a lean. The model's origin is 1.5 blocks above the feet, so the pivot is 1.5 down from it.
        // (m.lunge is in the model's own direction: negative is forward.)
        if (m.turn != 0F || m.lean != 0F || m.lunge != 0F) {
            ps.translate(0F, 0F, m.lunge / 16F);
            ps.translate(0F, 1.5F, 0F);
            ps.mulPose(Axis.YP.rotation(m.turn));
            ps.mulPose(Axis.XP.rotation(m.lean));
            ps.translate(0F, -1.5F, 0F);
        }
        int light = e.getPackedLight();
        int overlay = LivingEntityRenderer.getOverlayCoords(p, 0F);
        VertexConsumer base = buffers.getBuffer(RenderType.entityCutoutNoCull(texture(form)));
        m.renderToBuffer(ps, base, light, overlay, 1F, 1F, 1F, 1F);
        VertexConsumer lit = buffers.getBuffer(RenderType.eyes(glow(form)));
        m.renderToBuffer(ps, lit, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 1F, 1F, 1F, 1F);

        // items in the hands; the hand of a golem hangs much lower than a player's
        float handDepth = form == FormState.GOLEM ? 12F : 2F;
        boolean rightMain = p.getMainArm() == HumanoidArm.RIGHT;
        hold(p, rightMain ? p.getMainHandItem() : p.getOffhandItem(), false, m.rightArm, handDepth, ps, buffers, light);
        hold(p, rightMain ? p.getOffhandItem() : p.getMainHandItem(), true, m.leftArm, handDepth, ps, buffers, light);
        ps.popPose();
    }

    /** Same placement as the vanilla item layer, moved down by extra pixels for long arms. */
    private static void hold(Player p, ItemStack stack, boolean left, ModelPart arm, float extra,
                             PoseStack ps, MultiBufferSource buffers, int light) {
        if (stack.isEmpty()) return;
        ps.pushPose();
        arm.translateAndRotate(ps);
        ps.translate(0F, extra / 16F, 0F);
        ps.mulPose(Axis.XP.rotationDegrees(-90F));
        ps.mulPose(Axis.YP.rotationDegrees(180F));
        ps.translate((left ? -1F : 1F) / 16F, 0.125F, -0.625F);
        Minecraft.getInstance().getEntityRenderDispatcher().getItemInHandRenderer().renderItem(p, stack,
                left ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,
                left, ps, buffers, light);
        ps.popPose();
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut e) {
        FormClientData.clear();
        FormAttackData.clear();
    }
}
