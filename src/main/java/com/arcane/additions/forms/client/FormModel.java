package com.arcane.additions.forms.client;

import com.arcane.additions.forms.FormAttackData;
import com.arcane.additions.forms.FormClientData;
import com.arcane.additions.forms.FormState;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;

import java.lang.reflect.Method;

/**
 * A humanoid model with a body of its own. The seven standard parts (head, hat, body, arms, legs) are posed here, by
 * code that does what the vanilla animation does (head look, walking swing, punch swing) and nothing else: the vanilla
 * HumanoidModel.setupAnim is NOT called, because mods hook into it and turn the parts of any humanoid model into their
 * own pose, which scrambled these models.
 * The attack is the plain punch of the player with the main arm. It does not depend on the vanilla swing, which mods
 * such as Epic Fight replace, and it gets slower when the attack speed is lowered (the Golem).
 * In Epic Fight's battle mode the attacks are three hooks in a row: right, left, right (a combo that counts up while
 * the attacks follow each other). The punching arm is raised above shoulder height as soon as the attack starts and
 * stays there: a quick wind-up out to the side, a snapping strike that sweeps from the outside to the inside, a short
 * hold, a slower return. The opposite leg steps forward and the other hand stays up as a guard. The torso does not
 * move: the parts of this model are separate (the arms do not turn with the body), so turning or leaning the body
 * alone looks broken.
 * On top of that each form has idle, walking and casting motions of its own: the upper body bounces and shifts its
 * weight with every step, the head nods against the body, the Witch hovers a little and the tip of her hat sways.
 */
public class FormModel extends HumanoidModel<Player> {
    /** Length of an attack motion in ticks at the normal attack speed of 4.0. */
    private static final float ATTACK_TICKS = 9.0F;
    /** Length of the attack motions of the battle mode (only used when Epic Fight's own animation time cannot be read). */
    private static final float EF_ATTACK_TICKS = 13.0F;

    private final ModelPart[] parts;
    private final float[][] home;
    /** The three parts of the Witch's bent hat tip (null when the model has none) and their rest rotations. */
    private final ModelPart[] tips = new ModelPart[3];
    private final float[][] tipRest = new float[3][3];

    // offsets (model pixels, y down) of the current pose: the upper body (head, body, arms) and everything
    private float upDx, upDy, allDy;
    private boolean ef;
    private int combo;

    public FormModel(ModelPart root) {
        super(root, RenderType::entityCutoutNoCull);
        this.parts = new ModelPart[]{head, body, rightArm, leftArm, rightLeg, leftLeg};
        this.home = new float[parts.length][3];
        for (int i = 0; i < parts.length; i++) {
            home[i][0] = parts[i].x;
            home[i][1] = parts[i].y;
            home[i][2] = parts[i].z;
        }
        try {
            ModelPart t1 = hat.getChild("tip1");
            ModelPart t2 = t1.getChild("tip2");
            ModelPart t3 = t2.getChild("tip3");
            tips[0] = t1;
            tips[1] = t2;
            tips[2] = t3;
            for (int i = 0; i < 3; i++) {
                tipRest[i][0] = tips[i].xRot;
                tipRest[i][1] = tips[i].yRot;
                tipRest[i][2] = tips[i].zRot;
            }
        } catch (RuntimeException e) {
            tips[0] = tips[1] = tips[2] = null; // no hat tip in this model
        }
    }

    public void pose(Player p, float limbSwing, float limbAmount, float age, float netHeadYaw, float headPitch, float partial) {
        this.crouching = false;
        this.young = false;
        this.riding = false;
        this.ef = FormEf.battle(p);
        this.combo = FormAttackData.combo(p);
        this.attackTime = FormAttackData.progress(p, ef ? EF_ATTACK_TICKS : ATTACK_TICKS);
        int form = FormClientData.get(p.getUUID());
        basePose(p, limbSwing, limbAmount, age, netHeadYaw, headPitch);
        this.upDx = 0F;
        this.upDy = 0F;
        this.allDy = 0F;
        if (form == FormState.GOLEM) {
            golemMotion(limbSwing, limbAmount, age);
        } else if (form == FormState.WITCH) {
            witchMotion(casting(p), p.getMainArm(), limbSwing, limbAmount, age);
        }
        if (ef && attackTime > 0F) {
            efSwing(form);
        }
        for (int i = 0; i < parts.length; i++) {
            parts[i].x = home[i][0];
            parts[i].y = home[i][1] + allDy;
            parts[i].z = home[i][2];
            if (i < 4) { // head, body and arms ride on the bounce and the weight shift; the legs stay on the ground
                parts[i].x += upDx;
                parts[i].y += upDy;
            }
        }
        this.hat.copyFrom(this.head);
    }

    /** The vanilla pose, written out: look direction, walking swing and a little idle sway; then the punch. */
    private void basePose(Player p, float limbSwing, float limbAmount, float age, float netHeadYaw, float headPitch) {
        for (ModelPart part : parts) {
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

        float t = this.attackTime;
        if (t <= 0F) return;
        if (ef) return; // the battle mode has its own attack motions (efSwing)
        // the vanilla punch swing with the main arm
        ModelPart swing = p.getMainArm() == HumanoidArm.RIGHT ? rightArm : leftArm;
        body.yRot = Mth.sin(Mth.sqrt(t) * Mth.TWO_PI) * 0.2F;
        if (swing == leftArm) body.yRot *= -1F;
        rightArm.yRot += body.yRot;
        leftArm.yRot += body.yRot;
        leftArm.xRot += body.yRot;
        float f = 1F - t;
        f *= f;
        f *= f;
        f = 1F - f;
        float f1 = Mth.sin(f * Mth.PI);
        float f2 = Mth.sin(t * Mth.PI) * -(head.xRot - 0.7F) * 0.75F;
        swing.xRot -= f1 * 1.2F + f2;
        swing.yRot += body.yRot * 2F;
        swing.zRot += Mth.sin(t * Mth.PI) * -0.4F;
    }

    // ---- helpers ------------------------------------------------------------------------------------------------
    private static float lerp(float a, float b, float k) {
        return a + (b - a) * k;
    }

    private static float smooth(float x) {
        x = Mth.clamp(x, 0F, 1F);
        return x * x * (3F - 2F * x);
    }

    /** Fast at the start, slowing down at the end (0..1). */
    private static float easeOut(float x) {
        x = Mth.clamp(x, 0F, 1F);
        float i = 1F - x;
        return 1F - i * i * i;
    }

    /**
     * A punch over t (0..1): a quick wind-up to the wind value, a snapping strike to the strike value, a short hold,
     * then a slower return to rest.
     */
    private static float k(float t, float wind, float strike) {
        float a = smooth(t / 0.28F);
        float b = easeOut((t - 0.28F) / 0.14F);
        float c = smooth((t - 0.58F) / 0.42F);
        float v = lerp(lerp(0F, wind, a), strike, b);
        return lerp(v, 0F, c);
    }

    /**
     * The attacks of the battle mode: three hooks, right, left, right. Both arms move from their normal pose to the
     * attack pose within the first moments (and back at the end), so nothing jumps. The punching arm is held above
     * shoulder height the whole time and only swings sideways: drawn back out to the side, then swept inward; the
     * other hand stays up as a guard. The opposite leg steps forward and the body dips a little. The torso does not
     * move.
     */
    private void efSwing(int form) {
        float t = this.attackTime;
        boolean rightPunch = combo != 1; // 0: right, 1: left, 2: right
        float sg = rightPunch ? 1F : -1F;
        float env = smooth(t / 0.12F) * (1F - smooth((t - 0.85F) / 0.15F));

        // where the arms are without the attack
        float bRx = rightArm.xRot, bRy = rightArm.yRot, bRz = rightArm.zRot;
        float bLx = leftArm.xRot, bLy = leftArm.yRot, bLz = leftArm.zRot;

        // guard pose of the hand that does not hit
        float tRx, tRy, tRz, tLx, tLy, tLz;
        if (form == FormState.WITCH) {
            tRx = -0.6F; tRy = -0.25F; tRz = 0F;
            tLx = -0.7F; tLy = 0.25F; tLz = 0F;
        } else {
            tRx = -0.5F; tRy = 0F; tRz = 0F;
            tLx = -0.5F; tLy = 0F; tLz = 0F;
        }
        // the hand that hits: a little above shoulder height, out to the side and then in towards the middle
        float hx = -1.85F;
        float hy = sg * k(t, 0.9F, -0.5F);
        float hz = sg * k(t, 0.55F, 0.05F);
        if (rightPunch) {
            tRx = hx; tRy = hy; tRz = hz;
        } else {
            tLx = hx; tLy = hy; tLz = hz;
        }
        rightArm.xRot = lerp(bRx, tRx, env);
        rightArm.yRot = lerp(bRy, tRy, env);
        rightArm.zRot = lerp(bRz, tRz, env);
        leftArm.xRot = lerp(bLx, tLx, env);
        leftArm.yRot = lerp(bLy, tLy, env);
        leftArm.zRot = lerp(bLz, tLz, env);

        head.yRot -= sg * k(t, -0.05F, 0.12F);
        // the opposite leg steps forward, the other one pushes off
        ModelPart front = rightPunch ? leftLeg : rightLeg;
        ModelPart back = rightPunch ? rightLeg : leftLeg;
        front.xRot = -k(t, 0.1F, 0.5F);
        back.xRot = k(t, 0.05F, 0.28F);
        upDy += 0.5F * k(t, 0.2F, 1.4F);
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
        float w = Mth.clamp(limbAmount, 0F, 1F);
        float idleK = 1F - Mth.clamp(w * 3F, 0F, 1F);
        float c = limbSwing * 0.6662F;
        float breath = Mth.sin(age * 0.07F);
        float shift = Mth.sin(age * 0.03F);

        // heavy, wide stance, slow breathing and a weight shift from one leg to the other
        body.xRot += 0.03F + breath * 0.015F + 0.10F * w;   // leans into the walk
        head.xRot -= 0.03F + 0.08F * w;
        rightArm.zRot += 0.10F + breath * 0.03F + Math.abs(Mth.sin(c)) * 0.10F * w;
        leftArm.zRot -= 0.10F + breath * 0.03F + Math.abs(Mth.sin(c)) * 0.10F * w;
        rightLeg.zRot += 0.04F;
        leftLeg.zRot -= 0.04F;
        rightArm.xRot += breath * 0.05F * idleK;
        leftArm.xRot += breath * 0.05F * idleK;
        body.yRot += shift * 0.06F * idleK;
        rightLeg.xRot += shift * 0.05F * idleK;
        leftLeg.xRot -= shift * 0.05F * idleK;

        // stomping walk: the body sinks on every step, shifts its weight sideways, twists and rolls
        float twist = Mth.cos(c) * 0.20F * w;
        body.yRot += twist;
        head.yRot -= twist * 0.6F;
        body.zRot += Mth.sin(c) * 0.08F * w;
        head.zRot -= Mth.sin(c) * 0.05F * w;
        head.xRot += Mth.cos(2F * c) * 0.06F * w;           // the head nods with each step
        rightLeg.xRot *= 1.1F;
        leftLeg.xRot *= 1.1F;
        upDy += Math.abs(Mth.cos(c)) * 1.8F * w + breath * 0.35F * idleK;
        upDx += Mth.sin(c) * 1.0F * w + shift * 0.4F * idleK;
    }

    // ---- Witch ------------------------------------------------------------------------------------------------
    private void witchMotion(boolean casting, HumanoidArm mainArm, float limbSwing, float limbAmount, float age) {
        float w = Mth.clamp(limbAmount, 0F, 1F);
        float idleK = 1F - Mth.clamp(w * 2F, 0F, 1F);
        float c = limbSwing * 0.6662F;
        float sway = Mth.sin(age * 0.05F);
        float shift = Mth.sin(age * 0.03F);
        boolean attacking = this.attackTime > 0F;

        // she hovers a little when standing and bobs lightly when walking
        allDy += Mth.sin(age * 0.06F) * 0.6F * idleK - 0.3F;
        upDy += Math.abs(Mth.cos(c)) * 1.0F * w;
        upDx += Mth.sin(c) * 0.5F * w;

        // robe and hat sway, a lean into the walk, hips rolling, head nodding
        body.zRot += sway * 0.03F + Mth.sin(c) * 0.06F * w;
        head.zRot += sway * 0.04F - Mth.sin(c) * 0.05F * w;
        head.xRot += Mth.cos(2F * c) * 0.06F * w - 0.05F * w;
        body.xRot += 0.10F * w;
        body.yRot += Mth.cos(c) * 0.10F * w + shift * 0.04F * idleK;
        head.yRot -= Mth.cos(c) * 0.06F * w;
        rightLeg.xRot = rightLeg.xRot * 0.9F + shift * 0.03F * idleK;
        leftLeg.xRot = leftLeg.xRot * 0.9F - shift * 0.03F * idleK;

        // standing still: hands held in front of the chest; while attacking the arm that is not hitting keeps this pose
        float idle = 1F - Mth.clamp(w * 2F, 0F, 1F);
        boolean rightHits = mainArm == HumanoidArm.RIGHT;
        boolean holdRight = !attacking || !rightHits;
        boolean holdLeft = !attacking || rightHits;
        if (holdRight) {
            rightArm.xRot = lerp(rightArm.xRot, -0.6F + sway * 0.03F, attacking ? 1F : idle);
            rightArm.yRot = lerp(rightArm.yRot, -0.25F, attacking ? 1F : idle);
            if (attacking) rightArm.zRot = 0F;
        }
        if (holdLeft) {
            leftArm.xRot = lerp(leftArm.xRot, -0.7F, attacking ? 1F : idle);
            leftArm.yRot = lerp(leftArm.yRot, 0.25F, attacking ? 1F : idle);
            if (attacking) leftArm.zRot = 0F;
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

        // the bent tip of the hat follows through: each section a little later than the one before
        for (int i = 0; i < 3; i++) {
            if (tips[i] == null) continue;
            float lag = i * 0.7F;
            tips[i].xRot = tipRest[i][0] + Mth.sin(age * 0.09F - lag) * 0.07F + Mth.sin(c - lag) * 0.12F * w;
            tips[i].yRot = tipRest[i][1];
            tips[i].zRot = tipRest[i][2] + Mth.sin(age * 0.07F - lag + 1.0F) * 0.06F + Mth.cos(c - lag) * 0.08F * w;
        }
    }
}
