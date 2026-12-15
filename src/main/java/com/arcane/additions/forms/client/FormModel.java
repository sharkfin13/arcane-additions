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
 * Directions in this model's space (they are easy to get backwards): the FRONT of the model is -z, so a positive z
 * is backwards; a positive yRot of the body turns it to its own right (the right shoulder goes BACK); a negative xRot
 * raises an arm or a leg forward and a positive xRot of the body leans it forward.
 *
 * Epic Fight's battle mode has a fighting style of its own, shaped after Epic Fight's own fist combo (its timing and
 * the way it holds the punching arm level):
 * - Standing in battle mode the form keeps its hands in front (the Golem keeps its arms down close to its sides),
 *   one foot a little forward, with a light bounce.
 * - The attacks are three punches in a row: right, left, right (a combo that counts up while the attacks follow each
 *   other). The strike comes very early in the motion (a quick snap), the fist stays out on impact, and then
 *   everything goes back slowly. The punching arm is held level (shoulder height), drawn out to the side and then
 *   swept across in front of the body; the other arm swings back.
 * - The whole model turns on its feet and leans forward into the punch (the renderer applies turn, lean and lunge to
 *   the model as a whole: the parts of this model are separate, so turning only the body would leave the head and
 *   arms behind). On the punch the shoulder of the punching arm comes forward; before it, it is drawn back, and the
 *   whole model is drawn back a little with it so that no part moves forward before the strike. The head
 *   turns back so the eyes stay on the target. The opposite leg steps forward.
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
    private float upDx, upDy, allDy;
    /**
     * Movement of the model as a whole, applied by the renderer around the feet, in the model's own directions:
     * turn (radians, + = to its own right, so the right shoulder goes back), lean forward (radians) and a shift along
     * the model's z axis in pixels (negative = forward, the front of the model is -z). Doing it on the whole model
     * keeps the legs, body, head and arms together, which separate parts moved one by one cannot do.
     */
    public float turn, lean, lunge;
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
        this.allDy = 0F;
        this.turn = 0F;
        this.lean = 0F;
        this.lunge = 0F;
        if (form == FormState.GOLEM) {
            golemMotion(limbSwing, limbAmount, age);
        } else if (form == FormState.WITCH) {
            witchMotion(cast, p.getMainArm(), limbSwing, limbAmount, age);
        }
        float guard = guard(p, ef);
        if (guard > 0F) {
            guardStance(form, cast, guard, limbSwing, limbAmount, age);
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
     * A punch over t (0..1): a quick wind-up to the wind value, a snapping strike to the strike value (at about a
     * seventh of the way), a hold on impact, then a slower return to rest.
     */
    private static float k(float t, float wind, float strike) {
        float a = smooth(t / 0.10F);
        float b = easeOut((t - 0.10F) / 0.07F);
        float c = smooth((t - 0.5F) / 0.5F);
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
     * The stance of the battle mode when nothing is being hit: both hands in front (the Golem keeps its arms down
     * close to its sides, as the heavy arms stuck out in front looked like a step forward), the left foot a little
     * forward, a light bounce on the spot. The blend is how far the stance is in (so it can ease in and out). A
     * casting Witch keeps her casting arms.
     */
    private void guardStance(int form, boolean casting, float blend, float limbSwing, float limbAmount, float age) {
        float idle = 1F - Mth.clamp(limbAmount * 2F, 0F, 1F);
        if (!casting) {
            float rx, ry, lx, ly;
            if (form == FormState.WITCH) {
                rx = -0.65F; ry = -0.25F; lx = -0.75F; ly = 0.25F;
            } else {
                rx = -0.12F; ry = -0.1F; lx = -0.12F; ly = 0.1F;
            }
            float breath = Mth.sin(age * 0.07F);
            // the arms keep swinging with the steps while walking (the stance alone would hold them still)
            float walk = Mth.clamp(limbAmount, 0F, 1F) * blend * 0.9F;
            float c = limbSwing * 0.6662F;
            rightArm.xRot = lerp(rightArm.xRot, rx + breath * 0.02F, blend) + Mth.cos(c + Mth.PI) * walk;
            leftArm.xRot = lerp(leftArm.xRot, lx - breath * 0.02F, blend) + Mth.cos(c) * walk;
            rightArm.yRot = lerp(rightArm.yRot, ry, blend);
            leftArm.yRot = lerp(leftArm.yRot, ly, blend);
            rightArm.zRot = lerp(rightArm.zRot, 0F, blend);
            leftArm.zRot = lerp(leftArm.zRot, 0F, blend);
        }
        leftLeg.xRot += -0.08F * idle * blend;
        rightLeg.xRot += 0.08F * idle * blend;
        upDy += Mth.sin(age * 0.3F) * 0.15F * idle * blend;
    }

    /**
     * The attacks of the battle mode: three punches, right, left, right. The whole model turns on its feet: the
     * shoulder of the punching arm is drawn back a little (and the whole model with it, so that nothing moves forward
     * before the strike), then comes forward into the punch, and the model leans and steps forward as the fist lands;
     * the legs turn with it. The punching arm is held level (shoulder height); before the strike the fist is drawn
     * out to the side (not reaching forward), then it swings from the outside to the inside; the other arm swings
     * back. The opposite leg steps forward. Everything eases back to the stance at the end.
     */
    private void efSwing(int form) {
        float t = this.attackTime;
        boolean rightPunch = combo != 1; // 0: right, 1: left, 2: right
        float sg = rightPunch ? 1F : -1F;
        float env = smooth(t / 0.10F) * (1F - smooth((t - 0.8F) / 0.2F));

        // the model as a whole (the renderer applies these around the feet). A positive turn is to the model's own
        // right (the right shoulder goes back), so the right punch is drawn back with a positive turn and then comes
        // forward with a negative one; the front of the model is -z. The wind-up turn is small and the model is
        // drawn back (positive z) with it, so that the other shoulder does not come forward before the strike.
        float th = -sg * k(t, -0.15F, 0.55F);
        this.turn = th;
        this.lean = k(t, -0.04F, 0.17F);
        this.lunge = -k(t, -1.6F, 1.4F);
        head.yRot -= 0.7F * th; // the head turns back so the eyes stay on the target
        head.xRot += k(t, 0F, -0.1F);

        // the hitting arm is held level: drawn out to the side for the wind-up, then across in front of the body
        // (relative to the turned body: its direction in the world goes from about 1.0 to the side to slightly
        // across); the other arm swings back
        float hx = -1.6F;
        float hy = sg * k(t, 0.85F, 0.45F);
        float back = k(t, 0.1F, 0.45F);
        if (rightPunch) {
            rightArm.xRot = lerp(rightArm.xRot, hx, env);
            rightArm.yRot = lerp(rightArm.yRot, hy, env);
            rightArm.zRot = lerp(rightArm.zRot, 0F, env);
            leftArm.xRot += back;
        } else {
            leftArm.xRot = lerp(leftArm.xRot, hx, env);
            leftArm.yRot = lerp(leftArm.yRot, hy, env);
            leftArm.zRot = lerp(leftArm.zRot, 0F, env);
            rightArm.xRot += back;
        }

        // the opposite leg steps forward, the other one pushes off
        ModelPart stepLeg = rightPunch ? leftLeg : rightLeg;
        ModelPart pushLeg = rightPunch ? rightLeg : leftLeg;
        stepLeg.xRot += -k(t, 0.05F, 0.2F);
        pushLeg.xRot += k(t, 0.03F, 0.12F);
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
