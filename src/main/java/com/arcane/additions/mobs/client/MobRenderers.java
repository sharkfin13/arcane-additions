package com.arcane.additions.mobs.client;

import com.arcane.additions.ArcaneAdditions;
import com.arcane.additions.compat.EpicFightHooks;
import com.arcane.additions.compat.epicfight.EfClient;
import com.arcane.additions.mobs.AddonEntities;
import com.arcane.additions.mobs.LabyrinthMinotaur;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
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
        event.registerEntityRenderer(AddonEntities.MINOTAUR.get(), MinotaurRenderer::new);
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
}
