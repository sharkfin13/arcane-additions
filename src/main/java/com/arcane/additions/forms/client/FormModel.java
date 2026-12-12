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
 * animations cannot drive these models): the Golem breathes, shifts its weight, stomps and slams both fists down
 * with a step, the Witch sways, winds up and thrusts with a step and raises both arms when she casts.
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
        float idleK = 1F - Mth.clamp(walk * 3F, 0F, 1F);
        float breath = Mth.sin(age * 0.07F);
        float shift = Mth.sin(age * 0.03F);
        float t = this.attackTime;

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

        // stomping walk: the arms swing less, the body twists and rolls with each step
        rightArm.xRot *= 0.75F;
        leftArm.xRot *= 0.75F;
        float twist = Mth.cos(limbSwing * 0.6662F) * 0.18F * walk;
        body.yRot += twist;
        head.yRot -= twist * 0.6F;
        body.zRot += Mth.sin(limbSwing * 0.6662F) * 0.05F * walk;

        if (t > 0F) {
            // wind up with both fists over the head and a step back, then crash down with a step forward
            float up = -2.9F;
            float down = -0.2F;
            float arm;
            float lean;
            float tw;
            float legs;
            if (t < 0.35F) {
                float k = smooth(t / 0.35F);
                arm = up * k;
                lean = -0.12F * k;
                tw = 0.25F * k;
                legs = k;
            } else if (t < 0.6F) {
                float k = Mth.clamp((t - 0.35F) / 0.25F, 0F, 1F);
                k = k * k;
                arm = lerp(up, down, k);
                lean = lerp(-0.12F, 0.15F, k);
                tw = lerp(0.25F, -0.15F, k);
                legs = 1F;
            } else {
                float k = smooth((t - 0.6F) / 0.4F);
                arm = lerp(down, 0F, k);
                lean = lerp(0.15F, 0F, k);
                tw = lerp(-0.15F, 0F, k);
                legs = 1F - k;
            }
            rightArm.xRot = arm;
            leftArm.xRot = arm;
            rightArm.yRot = 0.12F;
            leftArm.yRot = -0.12F;
            rightArm.zRot = 0.10F;
            leftArm.zRot = -0.10F;
            body.yRot = tw;
            body.xRot += lean;
            head.xRot -= lean;          // the head stays level while the body leans
            head.yRot -= tw * 0.7F;
            leftLeg.xRot = -0.35F * legs;
            rightLeg.xRot = 0.25F * legs;
        }
    }

    // ---- Witch ------------------------------------------------------------------------------------------------
    private void witchMotion(boolean casting, float limbSwing, float limbAmount, float age) {
        float walk = Mth.clamp(limbAmount, 0F, 1F);
        float idleK = 1F - Mth.clamp(walk * 3F, 0F, 1F);
        float sway = Mth.sin(age * 0.05F);
        float shift = Mth.sin(age * 0.03F);
        float t = this.attackTime;

        // robe and hat sway, a little lean when she walks, weight shifting when she stands
        body.zRot += sway * 0.03F;
        head.zRot += sway * 0.04F;
        body.xRot += 0.06F * walk;
        body.yRot += Mth.cos(limbSwing * 0.6662F) * 0.08F * walk + shift * 0.04F * idleK;
        rightLeg.xRot = rightLeg.xRot * 0.8F + shift * 0.03F * idleK;
        leftLeg.xRot = leftLeg.xRot * 0.8F - shift * 0.03F * idleK;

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
            // wind up (arm pulled back, body turned, a step back), then thrust (arm straight out, a step forward)
            float arm;
            float tw;
            float lean;
            float rl;
            float ll;
            if (t < 0.3F) {
                float k = smooth(t / 0.3F);
                arm = lerp(-0.6F, 0.6F, k);
                tw = 0.35F * k;
                lean = -0.05F * k;
                rl = 0.3F * k;
                ll = -0.3F * k;
            } else if (t < 0.65F) {
                float k = Mth.clamp((t - 0.3F) / 0.2F, 0F, 1F);
                k = 1F - (1F - k) * (1F - k);
                arm = lerp(0.6F, -1.55F, k);
                tw = lerp(0.35F, -0.3F, k);
                lean = lerp(-0.05F, 0.12F, k);
                rl = lerp(0.3F, -0.5F, k);
                ll = lerp(-0.3F, 0.35F, k);
            } else {
                float k = smooth((t - 0.65F) / 0.35F);
                arm = lerp(-1.55F, -0.6F, k);
                tw = lerp(-0.3F, 0F, k);
                lean = lerp(0.12F, 0F, k);
                rl = lerp(-0.5F, 0F, k);
                ll = lerp(0.35F, 0F, k);
            }
            rightArm.xRot = arm;
            rightArm.yRot = -0.2F;
            body.yRot = tw;
            body.xRot += lean;
            head.yRot -= tw * 0.5F;
            rightLeg.xRot = rl;
            leftLeg.xRot = ll;
            // the left arm is held out for balance and does not follow the vanilla swing
            leftArm.xRot = -0.9F;
            leftArm.yRot = 0.3F;
            leftArm.zRot = 0F;
        }
    }
}
