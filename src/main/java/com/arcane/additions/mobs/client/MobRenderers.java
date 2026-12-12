package com.arcane.additions.mobs.client;

import com.arcane.additions.ArcaneAdditions;
import com.arcane.additions.compat.EpicFightHooks;
import com.arcane.additions.compat.epicfight.EfClient;
import com.arcane.additions.mobs.AddonEntities;
import com.arcane.additions.mobs.FenrirCub;
import com.arcane.additions.mobs.LabyrinthMinotaur;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/** Registers the renderers of the addon's mobs (client only). */
@Mod.EventBusSubscriber(modid = ArcaneAdditions.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class MobRenderers {
    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(AddonEntities.MINOTAUR.get(), MinotaurRenderer::new);
        event.registerEntityRenderer(AddonEntities.FENRIR_CUB.get(), FenrirRenderer::new);
    }

    public static class MinotaurRenderer extends GeoEntityRenderer<LabyrinthMinotaur> {
        public MinotaurRenderer(EntityRendererProvider.Context context) {
            super(context, new MinotaurModel());
            this.shadowRadius = 1.2F;
            this.addRenderLayer(new GlowLayer<>(this,
                    new ResourceLocation(ArcaneAdditions.MODID, "textures/entity/labyrinth_minotaur_glow.png")));
        }

        @Override
        public void render(LabyrinthMinotaur entity, float entityYaw, float partialTick, PoseStack poseStack,
                           MultiBufferSource bufferSource, int packedLight) {
            if (EpicFightHooks.loaded() && EfClient.render(entity, this, poseStack, bufferSource, packedLight, partialTick)) return;
            super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
        }
    }

    public static class FenrirRenderer extends GeoEntityRenderer<FenrirCub> {
        public FenrirRenderer(EntityRendererProvider.Context context) {
            super(context, new FenrirModel());
            this.shadowRadius = 0.5F;
            this.addRenderLayer(new GlowLayer<>(this,
                    new ResourceLocation(ArcaneAdditions.MODID, "textures/entity/fenrir_cub_glow.png")));
        }

        @Override
        public void render(FenrirCub entity, float entityYaw, float partialTick, PoseStack poseStack,
                           MultiBufferSource bufferSource, int packedLight) {
            if (EpicFightHooks.loaded() && EfClient.render(entity, this, poseStack, bufferSource, packedLight, partialTick)) return;
            super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
        }

        /** The cub does not tip over onto its side when it dies: its own death pose lays it flat on its belly. */
        protected float getDeathMaxRotation(FenrirCub animatable) {
            return 0.0F;
        }

        @Override
        public void preRender(PoseStack poseStack, FenrirCub animatable, BakedGeoModel model, MultiBufferSource bufferSource,
                              VertexConsumer buffer, boolean isReRender, float partialTick, int packedLight, int packedOverlay,
                              float red, float green, float blue, float alpha) {
            poseStack.scale(1.15F, 1.15F, 1.15F);
            super.preRender(poseStack, animatable, model, bufferSource, buffer, isReRender, partialTick, packedLight,
                    packedOverlay, red, green, blue, alpha);
        }
    }
}
