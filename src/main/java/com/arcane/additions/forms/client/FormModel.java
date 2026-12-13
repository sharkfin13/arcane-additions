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
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * A humanoid model with a body of its own. The seven standard parts (head, hat, body, arms, legs) are posed here, by
 * code that does what the vanilla animation does (head look, walking swing, punch swing) and nothing else: the vanilla
 * HumanoidModel.setupAnim is NOT called, because mods hook into it and turn the parts of any humanoid model into their
 * own pose, which scrambled these models.
 * The attack is the plain punch of the player with the main arm. It does not depend on the vanilla swing, which mods
 * such as Epic Fight replace, and it gets slower when the attack speed is lowered (the Golem).
 *
 * Epic Fight's battle mode has a fighting style of its own:
 * - Standing in battle mode the form keeps a guard: both fists up in front, one foot forward, a light bounce.
 * - The attacks are three hooks in a row: right, left, right (a combo that counts up while the attacks follow each
 *   other). Each starts from the guard: the punching arm goes up above shoulder height, is drawn back out to the side
 *   while the upper body coils the other way, then the body snaps through and the fist lands straight in front. After
 *   a short hold everything returns to the guard.
 * - The upper body (head, body and both arms) turns as one piece on the hips. The parts of this model are separate,
 *   so a turn has to move the shoulders along as well, exactly the way the vanilla punch does (the arm positions
 *   follow the body angle); the head turns only a little so the eyes stay on the target.
 * - The weight moves with the punch: the body dips while coiling and shifts to the side of the punching arm, then
 *   shifts across; the opposite leg steps forward, the other pushes off. On impact the whole upper body lunges
 *   forward and shakes a little.
 * On top of that each form has idle, walking and casting motions of its own: the upper body bounces and shifts its
 * weight with every step, the head nods against the body, the Witch hovers a little and the tip of her hat sways.
 */
public class FormModel extends HumanoidModel<Player> {
    /** Length of an attack motion in ticks at the normal attack speed of 4.0. */
    private static final float ATTACK_TICKS = 9.0F;
    /** Length of the attack motions of the battle mode (only used when Epic Fight's own animation time cannot be read). */
    private static final float EF_ATTACK_TICKS = 13.0F;
    /** How long it takes to go in and out of the guard stance, in seconds. */
    private static final float GUARD_SECONDS = 0.2F;

    private final ModelPart[] parts;
    private final float[][] home;
    /** The three parts of the Witch's bent hat tip (null when the model has none) and their rest rotations. */
    private final ModelPart[] tips = new ModelPart[3];
    private final float[][] tipRest = new float[3][3];

    // offsets (model pixels, y down) of the current pose: the upper body (head, body, arms) and everything
    private float upDx, upDy, upDz, allDy;
    /** Turn of the upper body (radians, + = right shoulder forward); the shoulders are moved along with it. */
    private float twist;
    private boolean ef;
    private int combo;

    /** How far each player is into the guard stance (0..1) and when it was last updated. */
    private static final class Guard {
        float value;
        long millis;
    }

    private static final Map<UUID, Guard> GUARDS = new HashMap<>();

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
        boolean cast = form == FormState.WITCH && casting(p);
        basePose(p, limbSwing, limbAmount, age, netHeadYaw, headPitch);
        this.upDx = 0F;
        this.upDy = 0F;
        this.upDz = 0F;
        this.allDy = 0F;
        this.twist = 0F;
        if (form == FormState.GOLEM) {
            golemMotion(limbSwing, limbAmount, age);
        } else if (form == FormState.WITCH) {
            witchMotion(cast, p.getMainArm(), limbSwing, limbAmount, age);
        }
        float guard = guard(p, ef);
        if (guard > 0F) {
            guardStance(form, cast, guard, limbAmount, age);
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
                parts[i].z += upDz;
            }
            if (i == 2 || i == 3) { // the shoulders turn with the upper body (same as the vanilla punch does)
                float dx = home[i][0] - home[1][0];
                parts[i].x += dx * (Mth.cos(twist) - 1F);
                parts[i].z -= dx * Mth.sin(twist);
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
     * A punch over t (0..1): a wind-up to the wind value, a very quick snapping strike to the strike value (at about a
     * third of the way), a hold on impact, then a slower return to rest.
     */
    private static float k(float t, float wind, float strike) {
        float a = smooth(t / 0.24F);
        float b = easeOut((t - 0.24F) / 0.09F);
        float c = smooth((t - 0.46F) / 0.54F);
        float v = lerp(lerp(0F, wind, a), strike, b);
        return lerp(v, 0F, c);
    }

    /** How far the player is into the guard stance: moves towards the target within GUARD_SECONDS. */
    private static float guard(Player p, boolean on) {
        long now = System.currentTimeMillis();
        if (GUARDS.size() > 64) GUARDS.clear();
        Guard g = GUARDS.get(p.getUUID());
        if (g == null) {
            g = new Guard();
            g.value = on ? 1F : 0F;
            g.millis = now;
            GUARDS.put(p.getUUID(), g);
            return g.value;
        }
        float dt = Mth.clamp((now - g.millis) / 1000F, 0F, 0.5F);
        g.millis = now;
        float step = dt / GUARD_SECONDS;
        float target = on ? 1F : 0F;
        g.value += Mth.clamp(target - g.value, -step, step);
        return g.value;
    }

    /**
     * The fighting stance of the battle mode when nothing is being hit: both fists up in front of the chest, the left
     * foot a little forward, a light bounce on the spot. The blend is how far the stance is in (so it can ease in and
     * out). A casting Witch keeps her casting arms.
     */
    private void guardStance(int form, boolean casting, float blend, float limbAmount, float age) {
        float idle = 1F - Mth.clamp(limbAmount * 2F, 0F, 1F);
        if (!casting) {
            float rx, ry, lx, ly;
            if (form == FormState.WITCH) {
                rx = -1.0F; ry = -0.35F; lx = -1.1F; ly = 0.35F;
            } else {
                rx = -0.95F; ry = -0.2F; lx = -0.95F; ly = 0.2F;
            }
            float breath = Mth.sin(age * 0.07F);
            rightArm.xRot = lerp(rightArm.xRot, rx + breath * 0.02F, blend);
            leftArm.xRot = lerp(leftArm.xRot, lx - breath * 0.02F, blend);
            rightArm.yRot = lerp(rightArm.yRot, ry, blend);
            leftArm.yRot = lerp(leftArm.yRot, ly, blend);
            rightArm.zRot = lerp(rightArm.zRot, 0F, blend);
            leftArm.zRot = lerp(leftArm.zRot, 0F, blend);
        }
        leftLeg.xRot += -0.12F * idle * blend;
        rightLeg.xRot += 0.12F * idle * blend;
        upDy += Mth.sin(age * 0.3F) * 0.25F * idle * blend;
    }

    /**
     * The attacks of the battle mode: three hooks, right, left, right. They start from the guard: the punching arm
     * is raised above shoulder height at once (and stays there), the upper body coils away and snaps through while
     * the arm sweeps from the outside to the inside and lands straight in front, the whole upper body lunges forward
     * on impact, the other fist stays up and turns with the body. The opposite leg steps forward, the weight dips and
     * shifts. Everything eases back to the guard at the end.
     */
    private void efSwing(int form) {
        float t = this.attackTime;
        boolean rightPunch = combo != 1; // 0: right, 1: left, 2: right
        float sg = rightPunch ? 1F : -1F;
        float env = smooth(t / 0.12F) * (1F - smooth((t - 0.85F) / 0.15F));

        // the upper body: coils back, then snaps through (+ = right shoulder forward)
        float th = sg * k(t, -0.5F, 0.6F);
        this.twist = th;
        body.yRot += th;
        head.yRot += 0.15F * th; // the head turns only a little: the eyes stay on the target

        // the hitting arm: above the shoulder line, out to the side and then straight in front on impact
        float hx = lerp(-1.75F, -1.6F, Math.max(0F, k(t, 0F, 1F)));
        float hy = sg * k(t, 1.15F, -0.2F);
        if (rightPunch) {
            rightArm.xRot = lerp(rightArm.xRot, hx, env);
            rightArm.yRot = lerp(rightArm.yRot, hy, env);
            rightArm.zRot = lerp(rightArm.zRot, 0F, env);
            leftArm.yRot += th; // the guard hand turns with the body
        } else {
            leftArm.xRot = lerp(leftArm.xRot, hx, env);
            leftArm.yRot = lerp(leftArm.yRot, hy, env);
            leftArm.zRot = lerp(leftArm.zRot, 0F, env);
            rightArm.yRot += th;
        }

        // the opposite leg steps forward, the other one pushes off
        ModelPart front = rightPunch ? leftLeg : rightLeg;
        ModelPart back = rightPunch ? rightLeg : leftLeg;
        front.xRot += -k(t, 0.12F, 0.38F);
        back.xRot += k(t, 0.06F, 0.22F);

        // the weight dips while coiling and moves from the side of the punching arm across
        upDy += k(t, 1.0F, 0.3F);
        upDx += -sg * k(t, 1.2F, -1.0F) * (form == FormState.GOLEM ? 1.3F : 1F);
        // the whole upper body leans into the punch (moves forward as one piece), and shakes a little on impact
        upDz += k(t, -0.8F, 2.4F);
        float ip = (t - 0.33F) / 0.13F;
        if (ip > 0F && ip < 1F) upDx += Mth.sin(ip * 40F) * 0.6F * (1F - ip);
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
        float swivel = Mth.cos(c) * 0.20F * w;
        body.yRot += swivel;
        head.yRot -= swivel * 0.6F;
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
