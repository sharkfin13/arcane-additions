package com.arcane.additions.mobs.client;

import com.arcane.additions.ArcaneAdditions;
import com.arcane.additions.mobs.BossMob;
import com.arcane.additions.mobs.MuscleBoss;
import com.arcane.additions.compat.EpicFightHooks;
import com.arcane.additions.compat.epicfight.EfClient;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/** Draws a boss at its size, with its glowing parts. */
public class BossRenderer<T extends BossMob> extends GeoEntityRenderer<T> {
    public BossRenderer(EntityRendererProvider.Context context, String name, float scale, float shadow) {
        super(context, new BossModel<T>(name, name.equals("weak_muscle")));
        this.shadowRadius = shadow;
        this.withScale(scale);
        this.addRenderLayer(new GlowLayer<>(this,
                new ResourceLocation(ArcaneAdditions.MODID, "textures/entity/" + name + "_glow.png")));
    }

    /** With Epic Fight its jointed skeleton and keyframe animations take over. */
    @Override
    public void render(T entity, float entityYaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer,
                       int packedLight) {
        if (EpicFightHooks.loaded() && EfClient.render(entity, this, poseStack, buffer, packedLight, partialTick)) return;
        super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);
    }

    /** The shy man wears his name over his head until the fight starts. */
    @Override
    public boolean shouldShowName(T entity) {
        if (entity instanceof MuscleBoss && !entity.isEngaged()) {
            var player = Minecraft.getInstance().player;
            return player != null && !entity.isInvisible() && entity.distanceToSqr(player) < 1024.0;
        }
        return super.shouldShowName(entity);
    }
}
