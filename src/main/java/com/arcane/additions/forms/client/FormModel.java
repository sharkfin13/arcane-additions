package com.arcane.additions.forms.client;

import com.arcane.additions.forms.FormClientData;
import com.arcane.additions.forms.FormState;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

import java.lang.reflect.Method;

/**
 * A humanoid model with a body of its own. The seven standard parts (head, hat, body, arms, legs) are posed by the
 * vanilla animation; everything else hangs on them as children and moves along. Vanilla moves the parts around
 * (arm x, leg y, ...), so their home positions are put back after the animation.
 * On top of the vanilla pose each form has idle, walking and casting motions of its own (the same with or without
 * Epic Fight, whose own animations cannot drive these models). Attacks use the normal player swing: the player
 * controls the form, so there are no special attack motions.
 */
public class FormModel extends HumanoidModel<Player> {
    private final ModelPart[] parts;
    private final float[][] home;

    public FormModel(ModelPart root) {
        super(root, RenderType::entityCutoutNoCull);
        this.parts = new ModelPart[]{head, body, rightArm, leftArm, rightLeg, leftLeg};
        this.home = new float[parts.length][3];
        for (int i = 0; i < parts.length; i++) {
            home[i][0] = parts[i].x;
            home[i][1] = parts[i].y;
            home[i][2] = parts[i].z;
        }
    }

    public void pose(Player p, float limbSwing, float limbAmount, float age, float netHeadYaw, float headPitch, float partial) {
        this.crouching = false;
        this.young = false;
        this.riding = false;
        this.attackTime = p.getAttackAnim(partial);
        this.prepareMobModel(p, limbSwing, limbAmount, partial);
        this.setupAnim(p, limbSwing, limbAmount, age, netHeadYaw, headPitch);
        int form = FormClientData.get(p.getUUID());
        if (form == FormState.GOLEM) {
            golemMotion(limbSwing, limbAmount, age);
        } else if (form == FormState.WITCH) {
            witchMotion(casting(p), limbSwing, limbAmount, age);
        }
        for (int i = 0; i < parts.length; i++) {
            parts[i].x = home[i][0];
            parts[i].y = home[i][1];
            parts[i].z = home[i][2];
        }
        this.hat.copyFrom(this.head);
    }

    // ---- helpers ------------------------------------------------------------------------------------------------
    private static float lerp(float a, float b, float k) {
        return a + (b - a) * k;
    }

    private static Method castingMethod;
    private static boolean castingLooked;

    /** Is the player in the middle of casting? (Looked up by name so that a different Iron's Spells cannot break the build.) */
    private static boolean casting(Player p) {
        try {
            if (!castingLooked) {
                castingLooked = true;
                castingMethod = MagicData.class.getMethod("isCasting");
            }
            if (castingMethod == null) return false;
            return (Boolean) castingMethod.invoke(MagicData.getPlayerMagicData(p));
        } catch (Throwable t) {
            castingMethod = null;
            return false;
        }
    }

    // ---- Golem ------------------------------------------------------------------------------------------------
    private void golemMotion(float limbSwing, float limbAmount, float age) {
        float walk = Mth.clamp(limbAmount, 0F, 1F);
        float idleK = 1F - Mth.clamp(walk * 3F, 0F, 1F);
        float breath = Mth.sin(age * 0.07F);
        float shift = Mth.sin(age * 0.03F);

        // heavy, wide stance, slow breathing and a weight shift from one leg to the other
        body.xRot += 0.03F + breath * 0.015F;
        head.xRot -= 0.03F;
        rightArm.zRot += 0.10F + breath * 0.03F;
        leftArm.zRot -= 0.10F + breath * 0.03F;
        rightLeg.zRot += 0.04F;
        leftLeg.zRot -= 0.04F;
        rightArm.xRot += breath * 0.04F * idleK;
        leftArm.xRot += breath * 0.04F * idleK;
        body.yRot += shift * 0.05F * idleK;
        rightLeg.xRot += shift * 0.04F * idleK;
        leftLeg.xRot -= shift * 0.04F * idleK;

        // stomping walk: the body twists and rolls with each step; the arms swing less (but a punch is left alone)
        if (this.attackTime <= 0F) {
            rightArm.xRot *= 0.75F;
            leftArm.xRot *= 0.75F;
        }
        float twist = Mth.cos(limbSwing * 0.6662F) * 0.18F * walk;
        body.yRot += twist;
        head.yRot -= twist * 0.6F;
        body.zRot += Mth.sin(limbSwing * 0.6662F) * 0.05F * walk;
    }

    // ---- Witch ------------------------------------------------------------------------------------------------
    private void witchMotion(boolean casting, float limbSwing, float limbAmount, float age) {
        float walk = Mth.clamp(limbAmount, 0F, 1F);
        float idleK = 1F - Mth.clamp(walk * 3F, 0F, 1F);
        float sway = Mth.sin(age * 0.05F);
        float shift = Mth.sin(age * 0.03F);
        boolean swinging = this.attackTime > 0F;

        // robe and hat sway, a little lean when she walks, weight shifting when she stands
        body.zRot += sway * 0.03F;
        head.zRot += sway * 0.04F;
        body.xRot += 0.06F * walk;
        body.yRot += Mth.cos(limbSwing * 0.6662F) * 0.08F * walk + shift * 0.04F * idleK;
        rightLeg.xRot = rightLeg.xRot * 0.8F + shift * 0.03F * idleK;
        leftLeg.xRot = leftLeg.xRot * 0.8F - shift * 0.03F * idleK;

        // standing still: hands held in front of the chest (the right arm is left to the swing while attacking)
        float idle = 1F - Mth.clamp(walk * 2F, 0F, 1F);
        if (!swinging) {
            rightArm.xRot = lerp(rightArm.xRot, -0.6F + sway * 0.03F, idle);
            rightArm.yRot = lerp(rightArm.yRot, -0.25F, idle);
        }
        leftArm.xRot = lerp(leftArm.xRot, -0.7F, idle);
        leftArm.yRot = lerp(leftArm.yRot, 0.25F, idle);
        if (swinging) {
            // vanilla would swing the left arm along with the body: hold it still instead
            leftArm.xRot = lerp(leftArm.xRot, -0.7F, 0.0F);
            leftArm.xRot = -0.7F;
            leftArm.yRot = 0.25F;
            leftArm.zRot = 0F;
        }

        if (casting) {
            // both arms out in front while a spell is being cast
            float tremble = Mth.sin(age * 0.45F) * 0.04F;
            rightArm.xRot = -1.45F + tremble;
            leftArm.xRot = -1.45F - tremble;
            rightArm.yRot = -0.15F;
            leftArm.yRot = 0.15F;
            body.xRot -= 0.05F;
        }
    }
}
