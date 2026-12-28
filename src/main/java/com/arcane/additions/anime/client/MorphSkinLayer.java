package com.arcane.additions.anime.client;

import com.arcane.additions.ArcaneAdditions;
import com.arcane.additions.anime.MorphData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Hardening and Steel: the skin itself turns to rough rock or to metal. */
public class MorphSkinLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final ResourceLocation ROCK = new ResourceLocation(ArcaneAdditions.MODID, "textures/entity/morph_hardening.png");
    private static final ResourceLocation STEEL = new ResourceLocation(ArcaneAdditions.MODID, "textures/entity/morph_steel.png");

    public MorphSkinLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack ps, MultiBufferSource buffers, int light, AbstractClientPlayer p, float swing, float amount,
                       float partial, float age, float headYaw, float headPitch) {
        if (p.isInvisible()) return;
        MorphData.Look look = MorphData.get(p.getUUID());
        if (look == null) return;
        ResourceLocation tex = look.kind().equals("hardening") ? ROCK : look.kind().equals("steel") ? STEEL : null;
        if (tex == null) return;
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(tex));
        getParentModel().renderToBuffer(ps, vc, light, OverlayTexture.NO_OVERLAY, 1F, 1F, 1F, 1F);
    }

    @Mod.EventBusSubscriber(modid = ArcaneAdditions.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static class Add {
        @SubscribeEvent
        public static void layers(EntityRenderersEvent.AddLayers e) {
            for (String skin : e.getSkins()) {
                LivingEntityRenderer<?, ?> renderer = e.getSkin(skin);
                if (renderer instanceof PlayerRenderer player) player.addLayer(new MorphSkinLayer(player));
            }
        }
    }
}
