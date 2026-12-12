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
 * On top of the vanilla pose each form has motions of its own (the same with or without Epic Fight, whose own
 * animations cannot drive these models): the Golem breathes, stomps and slams both fists down, the Witch sways,
 * holds her hands in front of her, thrusts when she hits and raises both arms when she casts.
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
    private static float smooth(float x) {
        x = Mth.clamp(x, 0F, 1F);
        return x * x * (3F - 2F * x);
    }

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
        float breath = Mth.sin(age * 0.07F);
        float t = this.attackTime;

        // heavy, wide stance and slow breathing
        body.xRot += 0.03F + breath * 0.015F;
        head.xRot -= 0.03F;
        rightArm.zRot += 0.10F + breath * 0.02F;
        leftArm.zRot -= 0.10F + breath * 0.02F;
        rightLeg.zRot += 0.04F;
        leftLeg.zRot -= 0.04F;

        // stomping walk: the arms swing less, the body twists and rolls with each step
        rightArm.xRot *= 0.75F;
        leftArm.xRot *= 0.75F;
        float twist = Mth.cos(limbSwing * 0.6662F) * 0.18F * walk;
        body.yRot += twist;
        head.yRot -= twist * 0.6F;
        body.zRot += Mth.sin(limbSwing * 0.6662F) * 0.05F * walk;

        if (t > 0F) {
            // both fists go up over the head, then crash down; the vanilla swing is thrown away for both arms
            float up = -2.7F;
            float down = -0.15F;
            float arm;
            float lean;
            if (t < 0.4F) {
                float k = smooth(t / 0.4F);
                arm = up * k;
                lean = -0.2F * k;
            } else if (t < 0.65F) {
                float k = (t - 0.4F) / 0.25F;
                k = k * k;
                arm = lerp(up, down, k);
                lean = lerp(-0.2F, 0.5F, k);
            } else {
                float k = smooth((t - 0.65F) / 0.35F);
                arm = lerp(down, 0F, k);
                lean = lerp(0.5F, 0F, k);
            }
            rightArm.xRot = arm;
            leftArm.xRot = arm;
            rightArm.yRot = 0.12F;
            leftArm.yRot = -0.12F;
            rightArm.zRot = 0.10F;
            leftArm.zRot = -0.10F;
            body.yRot = twist;
            body.xRot += lean;
            head.xRot -= lean * 0.6F;
        }
    }

    // ---- Witch ------------------------------------------------------------------------------------------------
    private void witchMotion(boolean casting, float limbSwing, float limbAmount, float age) {
        float walk = Mth.clamp(limbAmount, 0F, 1F);
        float sway = Mth.sin(age * 0.05F);
        float t = this.attackTime;

        // robe and hat sway, a little lean when she walks
        body.zRot += sway * 0.03F;
        head.zRot += sway * 0.04F;
        body.xRot += 0.06F * walk;
        body.yRot += Mth.cos(limbSwing * 0.6662F) * 0.08F * walk;
        rightLeg.xRot *= 0.8F;
        leftLeg.xRot *= 0.8F;

        // standing still: hands held in front of the chest
        float idle = 1F - Mth.clamp(walk * 2F, 0F, 1F);
        rightArm.xRot = lerp(rightArm.xRot, -0.6F + sway * 0.03F, idle);
        leftArm.xRot = lerp(leftArm.xRot, -0.7F, idle);
        rightArm.yRot = lerp(rightArm.yRot, -0.25F, idle);
        leftArm.yRot = lerp(leftArm.yRot, 0.25F, idle);

        if (casting) {
            // both arms out in front while a spell is being cast
            float tremble = Mth.sin(age * 0.45F) * 0.04F;
            rightArm.xRot = -1.45F + tremble;
            leftArm.xRot = -1.45F - tremble;
            rightArm.yRot = -0.15F;
            leftArm.yRot = 0.15F;
            body.xRot -= 0.05F;
        } else if (t > 0F) {
            // a thrust with the right arm; the left arm stays where it is (vanilla would swing it with the body)
            float swing = Mth.sin(t * Mth.PI);
            rightArm.xRot = -0.8F - swing * 0.9F;
            rightArm.yRot = (t - 0.5F) * 0.8F;
            body.yRot = (t - 0.5F) * 0.3F;
            leftArm.xRot = lerp(leftArm.xRot, -0.7F, 1F - Mth.clamp(walk * 2F, 0F, 1F) * 0.0F);
            leftArm.yRot = 0.25F;
            leftArm.zRot = 0F;
        }
    }
}
