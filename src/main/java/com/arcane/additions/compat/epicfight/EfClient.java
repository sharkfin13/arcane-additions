package com.arcane.additions.compat.epicfight;

import com.arcane.additions.ArcaneAdditions;
import com.arcane.additions.mobs.AddonEntities;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.EntityType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.eventbus.api.IEventBus;
import yesman.epicfight.api.asset.AssetAccessor;
import yesman.epicfight.api.client.forgeevent.PatchedRenderersEvent;
import yesman.epicfight.api.client.model.Meshes;
import yesman.epicfight.api.client.model.SkinnedMesh;
import yesman.epicfight.api.model.Armature;
import yesman.epicfight.client.ClientEngine;
import yesman.epicfight.client.events.engine.RenderEngine;
import yesman.epicfight.client.renderer.patched.entity.PatchedEntityRenderer;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

/** Epic Fight support (client): the skinned meshes and the renderer that draws them. */
public final class EfClient {
    public static final Meshes.MeshAccessor<SkinnedMesh> MINOTAUR_MESH = Meshes.MeshAccessor.create(
            ArcaneAdditions.MODID, "entity/labyrinth_minotaur", loader -> loader.loadSkinnedMesh(SkinnedMesh::new));

    public static final Meshes.MeshAccessor<SkinnedMesh> DRAGERION_MESH = mesh("dragerion");
    public static final Meshes.MeshAccessor<SkinnedMesh> PIG_BOB_MESH = mesh("pig_bob");
    public static final Meshes.MeshAccessor<SkinnedMesh> MUSCLE_MESH = mesh("weak_muscle");

    private static Meshes.MeshAccessor<SkinnedMesh> mesh(String name) {
        return Meshes.MeshAccessor.create(ArcaneAdditions.MODID, "entity/" + name,
                loader -> loader.loadSkinnedMesh(SkinnedMesh::new));
    }

    private static void boss(PatchedRenderersEvent.Add event, EntityType<?> type, Meshes.MeshAccessor<SkinnedMesh> mesh,
                             String name) {
        event.addPatchedEntityRenderer(type, t -> new MobRenderer(mesh,
                new ResourceLocation(ArcaneAdditions.MODID, "textures/entity/" + name + "_glow.png")));
    }

    private EfClient() {
    }

    public static void init(IEventBus modBus) {
        modBus.addListener(EfClient::addRenderers);
    }

    private static void addRenderers(PatchedRenderersEvent.Add event) {
        event.addPatchedEntityRenderer(AddonEntities.MINOTAUR.get(), type -> new MobRenderer(MINOTAUR_MESH,
                new ResourceLocation(ArcaneAdditions.MODID, "textures/entity/labyrinth_minotaur_glow.png")));
        boss(event, AddonEntities.DRAGERION.get(), DRAGERION_MESH, "dragerion");
        boss(event, AddonEntities.PIG_BOB.get(), PIG_BOB_MESH, "pig_bob");
        boss(event, AddonEntities.MUSCLE.get(), MUSCLE_MESH, "weak_muscle");
    }

    /**
     * Called by the GeckoLib renderers of the mobs: if Epic Fight animates this entity, draw its skinned mesh
     * instead and return true. (GeckoLib renderers are not LivingEntityRenderers, so Epic Fight would not take them
     * over by itself.)
     */
    public static boolean render(LivingEntity entity, EntityRenderer<?> renderer, PoseStack poseStack,
                                 MultiBufferSource buffer, int packedLight, float partialTick) {
        ClientEngine engine = ClientEngine.getInstance();
        if (engine == null || engine.renderEngine == null) return false;
        RenderEngine renderEngine = engine.renderEngine;
        if (!renderEngine.hasRendererFor(entity)) return false;
        LivingEntityPatch<?> patch = EpicFightCapabilities.getEntityPatch(entity, LivingEntityPatch.class);
        if (patch == null || !patch.overrideRender() || patch.getArmature() == null) return false;
        renderEngine.renderEntityArmatureModel(entity, patch, renderer, buffer, poseStack, packedLight, partialTick);
        return true;
    }

    /** Draws the skinned mesh with the entity's texture, then its glowing parts (eyes, runes) at full brightness. */
    public static class MobRenderer extends PatchedEntityRenderer<LivingEntity, LivingEntityPatch<LivingEntity>, EntityRenderer<LivingEntity>, SkinnedMesh> {
        private final AssetAccessor<SkinnedMesh> mesh;
        private final ResourceLocation glow;

        public MobRenderer(AssetAccessor<SkinnedMesh> mesh, ResourceLocation glow) {
            this.mesh = mesh;
            this.glow = glow;
        }

        @Override
        public void render(LivingEntity entity, LivingEntityPatch<LivingEntity> entitypatch, EntityRenderer<LivingEntity> renderer,
                           MultiBufferSource buffer, PoseStack poseStack, int packedLight, float partialTicks) {
            super.render(entity, entitypatch, renderer, buffer, poseStack, packedLight, partialTicks);
            Minecraft mc = Minecraft.getInstance();
            boolean invisible = entity.isInvisible();
            ResourceLocation texture = renderer.getTextureLocation(entity);
            Armature armature = entitypatch.getArmature();
            poseStack.pushPose();
            this.mulPoseStack(poseStack, armature, entity, entitypatch, partialTicks);
            this.setArmaturePose(entitypatch, armature, partialTicks);
            SkinnedMesh skinned = this.mesh.get();
            int overlay = OverlayTexture.pack(0, OverlayTexture.v(entity.hurtTime > 0 || entity.deathTime > 0));
            float alpha = invisible ? (entity.isInvisibleTo(mc.player) ? 0.0F : 0.15F) : 1.0F;
            if (alpha > 0.0F) {
                // The normal render type also feeds the outline buffer when the entity is glowing (the red frame of
                // Epic Fight's target indicator); drawing only RenderType.outline would leave the body invisible.
                skinned.draw(poseStack, buffer, RenderType.entityCutoutNoCull(texture), packedLight, 1.0F, 1.0F, 1.0F, alpha, overlay, armature, armature.getPoseMatrices());
            }
            if (!invisible) {
                skinned.draw(poseStack, buffer, RenderType.eyes(this.glow), LightTexture.FULL_BRIGHT, 1.0F, 1.0F, 1.0F, 1.0F,
                        OverlayTexture.NO_OVERLAY, armature, armature.getPoseMatrices());
            }
            poseStack.popPose();
        }

        @Override
        public AssetAccessor<SkinnedMesh> getDefaultMesh() {
            return this.mesh;
        }
    }
}
