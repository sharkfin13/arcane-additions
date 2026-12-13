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
 * In Epic Fight's battle mode each form has three attack motions of its own instead (a combo that counts up while the
 * attacks follow each other). The arms do the work there; the torso only moves a little.
 * On top of that each form has idle, walking and casting motions of its own: the upper body bounces and shifts its
 * weight with every step, the head nods against the body, the Witch hovers a little and the tip of her hat sways.
 */
public class FormModel extends HumanoidModel<Player> {
    /** Length of an attack motion in ticks at the normal attack speed of 4.0. */
    private static final float ATTACK_TICKS = 9.0F;
    /** Length of the attack motions of the battle mode. */
    private static final float EF_ATTACK_TICKS = 13.0F;
    /** How much of the torso, head and body-height motion of the battle-mode attacks is kept (1 = all of it). */
    private static final float EF_TORSO = 0.4F;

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
            // the torso keeps only a part of what the attack adds to it
            float bx = body.xRot, by = body.yRot, hx = head.xRot, ux = upDx, uy = upDy;
            efSwing(form, p.getMainArm());
            body.xRot = bx + (body.xRot - bx) * EF_TORSO;
            body.yRot = by + (body.yRot - by) * EF_TORSO;
            head.xRot = hx + (head.xRot - hx) * EF_TORSO;
            upDx = ux;
            upDy = uy + (upDy - uy) * EF_TORSO;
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

    /** A swing over t (0..1): from rest to the wind-up value, then to the strike value, then back to rest. */
    private static float k(float t, float wind, float strike) {
        float a = smooth(t / 0.35F);
        float b = smooth((t - 0.35F) / 0.25F);
        float c = smooth((t - 0.6F) / 0.4F);
        float v = lerp(lerp(0F, wind, a), strike, b);
        return lerp(v, 0F, c);
    }

    /**
     * The attack motions of the battle mode. Golem: an overhead slam, a sweeping backhand, a two-handed slam.
     * Witch: a slash across, the slash back, a two-handed thrust.
     */
    private void efSwing(int form, HumanoidArm main) {
        float t = this.attackTime;
        boolean r = main == HumanoidArm.RIGHT;
        ModelPart hit = r ? rightArm : leftArm;
        ModelPart off = r ? leftArm : rightArm;
        float s = r ? 1F : -1F;
        if (form == FormState.GOLEM) {
            switch (combo) {
                case 0 -> { // overhead slam
                    hit.xRot = k(t, -3.0F, -0.2F);
                    hit.yRot = 0F;
                    hit.zRot = 0F;
                    body.xRot += k(t, -0.25F, 0.4F);
                    head.xRot += k(t, -0.1F, 0.2F);
                    upDy += k(t, -1.2F, 2.4F);
                }
                case 1 -> { // backhand sweep with the other arm
                    off.xRot = -1.2F * smooth(t / 0.3F) * (1F - smooth((t - 0.6F) / 0.4F));
                    off.yRot = s * k(t, 1.2F, -1.4F);
                    off.zRot = 0F;
                    body.yRot += s * k(t, 0.7F, -0.8F);
                }
                default -> { // two-handed slam
                    rightArm.xRot = k(t, -3.1F, -0.1F);
                    leftArm.xRot = k(t, -3.1F, -0.1F);
                    rightArm.yRot = 0F;
                    leftArm.yRot = 0F;
                    body.xRot += k(t, -0.35F, 0.55F);
                    head.xRot += k(t, -0.15F, 0.25F);
                    upDy += k(t, -1.5F, 3F);
                }
            }
        } else {
            switch (combo) {
                case 0 -> { // slash across
                    hit.xRot = k(t, -1.9F, -1.3F);
                    hit.yRot = s * k(t, -0.9F, 0.9F);
                    hit.zRot = 0F;
                    body.yRot += s * k(t, -0.3F, 0.35F);
                }
                case 1 -> { // slash back
                    hit.xRot = k(t, -1.3F, -1.7F);
                    hit.yRot = s * k(t, 0.9F, -0.9F);
                    hit.zRot = 0F;
                    body.yRot += s * k(t, 0.3F, -0.35F);
                }
                default -> { // two-handed thrust
                    rightArm.xRot = k(t, -1.2F, -1.65F);
                    leftArm.xRot = k(t, -1.2F, -1.65F);
                    rightArm.yRot = -0.1F;
                    leftArm.yRot = 0.1F;
                    body.xRot += k(t, -0.1F, 0.25F);
                }
            }
        }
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
