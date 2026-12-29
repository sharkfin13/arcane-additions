package com.arcane.additions.mobs.client;

import com.arcane.additions.ArcaneAdditions;
import com.arcane.additions.anime.DoubleRenderer;
import com.arcane.additions.compat.EpicFightHooks;
import com.arcane.additions.compat.epicfight.EfClient;
import com.arcane.additions.forms.client.FormLayers;
import com.arcane.additions.mobs.AddonEntities;
import com.arcane.additions.mobs.AmethystWitch;
import com.arcane.additions.mobs.MossGuardian;
import com.arcane.additions.mobs.LabyrinthMinotaur;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/** Registers the renderers of the addon's mobs (client only). */
@Mod.EventBusSubscriber(modid = ArcaneAdditions.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class MobRenderers {
    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(AddonEntities.DOUBLE.get(), DoubleRenderer::new);
        event.registerEntityRenderer(AddonEntities.FX.get(), com.arcane.additions.anime.FxRenderer::new);
        event.registerEntityRenderer(AddonEntities.MINOTAUR.get(), MinotaurRenderer::new);
        event.registerEntityRenderer(AddonEntities.DRAGERION.get(), ctx -> new BossRenderer<>(ctx, "dragerion", 1.85F, 3.6F));
        event.registerEntityRenderer(AddonEntities.PIG_BOB.get(), ctx -> new BossRenderer<>(ctx, "pig_bob", 1.45F, 1.3F));
        event.registerEntityRenderer(AddonEntities.MUSCLE.get(), ctx -> new BossRenderer<>(ctx, "weak_muscle", 1.1F, 0.7F));
        event.registerEntityRenderer(AddonEntities.MOSS_GUARDIAN.get(), ctx -> new FormMobRenderer<MossGuardian>(ctx,
                FormLayers.GOLEM, "form_golem", 1.0F, 0.6F));
        event.registerEntityRenderer(AddonEntities.AMETHYST_WITCH.get(), ctx -> new FormMobRenderer<AmethystWitch>(ctx,
                FormLayers.WITCH, "form_witch", 0.78F, 0.4F));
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

    /** Draws a mob with one of the old transformation models (and its glow texture on top). */
    public static class FormMobRenderer<T extends Mob> extends MobRenderer<T, FormMobModel<T>> {
        private final ResourceLocation texture;
        private final float modelScale;

        public FormMobRenderer(EntityRendererProvider.Context context, ModelLayerLocation layer, String name,
                               float modelScale, float shadow) {
            super(context, new FormMobModel<T>(context.bakeLayer(layer)), shadow);
            this.texture = new ResourceLocation(ArcaneAdditions.MODID, "textures/entity/" + name + ".png");
            this.modelScale = modelScale;
            ResourceLocation glow = new ResourceLocation(ArcaneAdditions.MODID, "textures/entity/" + name + "_glow.png");
            this.addLayer(new RenderLayer<T, FormMobModel<T>>(this) {
                @Override
                public void render(PoseStack ps, MultiBufferSource buffers, int light, T entity, float limbSwing,
                                   float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
                    if (entity.isInvisible()) return;
                    this.getParentModel().renderToBuffer(ps, buffers.getBuffer(RenderType.eyes(glow)),
                            LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 1F, 1F, 1F, 1F);
                }
            });
        }

        @Override
        public ResourceLocation getTextureLocation(T entity) {
            return texture;
        }

        @Override
        protected void scale(T entity, PoseStack ps, float partialTick) {
            ps.scale(modelScale, modelScale, modelScale);
        }
    }
}
