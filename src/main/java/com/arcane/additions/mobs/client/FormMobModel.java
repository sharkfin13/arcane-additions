package com.arcane.additions.mobs.client;

import com.arcane.additions.mobs.AmethystWitch;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;

/**
 * The body of the Moss Guardian and the Amethyst Witch: the same parts as the old transformation models (built from
 * assets/arcane_additions/forms/*.json). The pose is written here directly (look direction, walking swing, a punch
 * with the right arm, and raised arms when the Witch casts), and not by the vanilla HumanoidModel code.
 */
public class FormMobModel<T extends Mob> extends HumanoidModel<T> {
    public FormMobModel(ModelPart root) {
        super(root, RenderType::entityCutoutNoCull);
    }

    @Override
    public void setupAnim(T mob, float limbSwing, float limbAmount, float age, float netHeadYaw, float headPitch) {
        for (ModelPart part : new ModelPart[]{head, body, rightArm, leftArm, rightLeg, leftLeg}) {
            part.xRot = 0F;
            part.yRot = 0F;
            part.zRot = 0F;
        }
        head.yRot = netHeadYaw * Mth.DEG_TO_RAD;
        head.xRot = Mth.clamp(headPitch, -80F, 80F) * Mth.DEG_TO_RAD;

        float lm = Mth.clamp(limbAmount, 0F, 1F);
        float c = limbSwing * 0.6662F;
        rightArm.xRot = Mth.cos(c + Mth.PI) * lm;
        leftArm.xRot = Mth.cos(c) * lm;
        rightLeg.xRot = Mth.cos(c) * 1.4F * lm;
        leftLeg.xRot = Mth.cos(c + Mth.PI) * 1.4F * lm;
        // the arms hang loosely and sway a little
        rightArm.zRot += Mth.cos(age * 0.09F) * 0.05F + 0.05F;
        leftArm.zRot -= Mth.cos(age * 0.09F) * 0.05F + 0.05F;
        rightArm.xRot += Mth.sin(age * 0.067F) * 0.05F;
        leftArm.xRot -= Mth.sin(age * 0.067F) * 0.05F;

        if (mob instanceof AmethystWitch w && w.isCasting()) {
            // both arms raised in front while a bolt is cast
            rightArm.xRot = -1.45F + Mth.sin(age * 0.5F) * 0.05F;
            leftArm.xRot = -1.45F - Mth.sin(age * 0.5F) * 0.05F;
            rightArm.yRot = -0.15F;
            leftArm.yRot = 0.15F;
        }

        float t = this.attackTime;
        if (t > 0F) {
            // the vanilla punch swing with the right arm
            body.yRot = Mth.sin(Mth.sqrt(t) * Mth.TWO_PI) * 0.2F;
            rightArm.yRot += body.yRot;
            leftArm.yRot += body.yRot;
            leftArm.xRot += body.yRot;
            float f = 1F - t;
            f *= f;
            f *= f;
            f = 1F - f;
            float f1 = Mth.sin(f * Mth.PI);
            float f2 = Mth.sin(t * Mth.PI) * -(head.xRot - 0.7F) * 0.75F;
            rightArm.xRot -= f1 * 1.2F + f2;
            rightArm.yRot += body.yRot * 2F;
            rightArm.zRot += Mth.sin(t * Mth.PI) * -0.4F;
        }
        this.hat.copyFrom(this.head);
    }
}
