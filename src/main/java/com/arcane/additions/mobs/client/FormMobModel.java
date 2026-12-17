package com.arcane.additions.mobs.client;

import com.arcane.additions.mobs.AmethystWitch;
import com.arcane.additions.mobs.MobAction;
import com.arcane.additions.mobs.MossGuardian;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;

/**
 * The body of the Golem (MossGuardian) and the Sorceress (AmethystWitch) (parts built from
 * assets/arcane_additions/forms/*.json). The vanilla HumanoidModel.setupAnim is NOT called: the pose is written here.
 *
 * The parts of these models are all separate (none is the child of another), so the head and the arms are ATTACHED to
 * the body here by hand: the body turns and leans around its pivot (the hips), and the neck and the shoulders are
 * carried along with it (their positions are turned around the hips, and the body's rotation is put in front of
 * their own). The rotations of the head and the arms below are therefore relative to the body. The legs stay on the
 * ground.
 *
 * Directions: the front of the model is -z; a negative xRot raises an arm or leg forward, a positive xRot of the body
 * leans it forward, a positive yRot of the body turns its right shoulder back; positive y is DOWN; the model's right
 * is -x. For a raised arm a positive yRot moves the right fist outwards (to the right).
 *
 * Every attack goes (see MobAction): wind-up, a quick snap into the strike, the strike held for a moment (the
 * impact), then a slow return. Getting hurt makes both of them flinch.
 */
public class FormMobModel<T extends Mob> extends HumanoidModel<T> {
    private final ModelPart[] parts;
    private final float[][] home;
    private final ModelPart[] tips = new ModelPart[3];
    private final float[][] tipRest = new float[3][3];
    private float upDx, upDy, allDy;
    // the motion being played: its tick (with the partial tick), hit tick and end tick
    private float as;
    private int ahit, aend;

    public FormMobModel(ModelPart root) {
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

    // ---- helpers ----------------------------------------------------------------------------------------------------
    private static float lerp(float a, float b, float k) {
        return a + (b - a) * k;
    }

    private static float smooth(float x) {
        x = Mth.clamp(x, 0F, 1F);
        return x * x * (3F - 2F * x);
    }

    private static float easeOut(float x) {
        x = Mth.clamp(x, 0F, 1F);
        float i = 1F - x;
        return 1F - i * i * i;
    }

    /** The value of the current motion: 0 -> wind (wind-up) -> strike (snap, then held) -> 0 (slow return). */
    private float a(float wind, float strike) {
        float s = as;
        int h0 = ahit - MobAction.SNAP;
        int held = ahit + MobAction.HOLD;
        if (s < h0) return lerp(0F, wind, smooth(s / h0));
        if (s < ahit) return lerp(wind, strike, easeOut((s - h0) / MobAction.SNAP));
        if (s < held) return strike;
        return lerp(strike, 0F, smooth((s - held) / (aend - held)));
    }

    /** True during the moment of impact (the strike is held). */
    private boolean impact() {
        return as >= ahit && as < ahit + MobAction.HOLD;
    }

    /** Rotation matrix of a ModelPart (Rz * Ry * Rx), row-major. */
    private static float[] rot(float x, float y, float z) {
        float cx = Mth.cos(x), sx = Mth.sin(x), cy = Mth.cos(y), sy = Mth.sin(y), cz = Mth.cos(z), sz = Mth.sin(z);
        return new float[]{
                cz * cy, cz * sy * sx - sz * cx, cz * sy * cx + sz * sx,
                sz * cy, sz * sy * sx + cz * cx, sz * sy * cx - cz * sx,
                -sy, cy * sx, cy * cx};
    }

    private static float[] mul(float[] a, float[] b) {
        float[] m = new float[9];
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) {
                m[r * 3 + c] = a[r * 3] * b[c] + a[r * 3 + 1] * b[3 + c] + a[r * 3 + 2] * b[6 + c];
            }
        }
        return m;
    }

    /** Puts the head and the arms on the body (see the class comment) and the legs on the ground. */
    private void attach() {
        float bx = home[1][0] + upDx, by = home[1][1] + upDy + allDy, bz = home[1][2];
        body.x = bx;
        body.y = by;
        body.z = bz;
        float[] b = rot(body.xRot, body.yRot, body.zRot);
        for (int i : new int[]{0, 2, 3}) {
            ModelPart p = parts[i];
            float ox = home[i][0] - home[1][0], oy = home[i][1] - home[1][1], oz = home[i][2] - home[1][2];
            p.x = bx + b[0] * ox + b[1] * oy + b[2] * oz;
            p.y = by + b[3] * ox + b[4] * oy + b[5] * oz;
            p.z = bz + b[6] * ox + b[7] * oy + b[8] * oz;
            float[] m = mul(b, rot(p.xRot, p.yRot, p.zRot));
            p.yRot = (float) Math.asin(Mth.clamp(-m[6], -1F, 1F));
            p.xRot = (float) Math.atan2(m[7], m[8]);
            p.zRot = (float) Math.atan2(m[3], m[0]);
        }
        for (int i = 4; i < 6; i++) {
            parts[i].x = home[i][0];
            parts[i].y = home[i][1] + allDy;
            parts[i].z = home[i][2];
        }
    }

    @Override
    public void setupAnim(T mob, float limbSwing, float limbAmount, float age, float netHeadYaw, float headPitch) {
        for (ModelPart part : parts) {
            part.xRot = 0F;
            part.yRot = 0F;
            part.zRot = 0F;
        }
        upDx = 0F;
        upDy = 0F;
        allDy = 0F;
        head.yRot = netHeadYaw * Mth.DEG_TO_RAD;
        head.xRot = Mth.clamp(headPitch, -80F, 80F) * Mth.DEG_TO_RAD;

        float w = Mth.clamp(limbAmount, 0F, 1F);
        float c = limbSwing * 0.6662F;
        rightArm.xRot = Mth.cos(c + Mth.PI) * w;
        leftArm.xRot = Mth.cos(c) * w;
        rightLeg.xRot = Mth.cos(c) * 1.4F * w;
        leftLeg.xRot = Mth.cos(c + Mth.PI) * 1.4F * w;

        float frac = age - (int) age; // the part of a tick that has passed (age = tick count + partial tick)
        float hurt = mob.hurtTime > 0 ? smooth((mob.hurtTime - frac) / 10F) : 0F;
        if (mob instanceof MossGuardian g) {
            golem(g, w, c, age, frac, hurt);
        } else if (mob instanceof AmethystWitch wi) {
            witch(wi, w, c, age, frac, hurt);
        }
        attach();
        this.hat.copyFrom(this.head);
    }

    // ---- Golem ------------------------------------------------------------------------------------------------------
    private void golem(MossGuardian g, float w, float c, float age, float frac, float hurt) {
        float idleK = 1F - Mth.clamp(w * 3F, 0F, 1F);
        float breath = Mth.sin(age * 0.07F);
        float shift = Mth.sin(age * 0.03F);

        // heavy, wide stance, slow breathing and a weight shift from one leg to the other
        body.xRot += 0.03F + breath * 0.015F + 0.08F * w;
        head.xRot -= 0.03F + 0.06F * w;
        rightArm.zRot += 0.10F + breath * 0.03F + Math.abs(Mth.sin(c)) * 0.08F * w;
        leftArm.zRot -= 0.10F + breath * 0.03F + Math.abs(Mth.sin(c)) * 0.08F * w;
        rightLeg.zRot += 0.04F;
        leftLeg.zRot -= 0.04F;
        rightArm.xRot *= 0.75F;
        leftArm.xRot *= 0.75F;
        rightArm.xRot += breath * 0.05F * idleK;
        leftArm.xRot += breath * 0.05F * idleK;
        body.yRot += shift * 0.06F * idleK;
        rightLeg.xRot += shift * 0.05F * idleK;
        leftLeg.xRot -= shift * 0.05F * idleK;

        // stomping walk: the body sinks on every step, shifts its weight sideways and swings its shoulders
        float swivel = Mth.cos(c) * 0.16F * w;
        body.yRot += swivel;
        head.yRot -= swivel * 0.8F;
        body.zRot += Mth.sin(c) * 0.05F * w;
        head.zRot -= Mth.sin(c) * 0.04F * w;
        head.xRot += Mth.cos(2F * c) * 0.05F * w;
        rightLeg.xRot *= 1.1F;
        leftLeg.xRot *= 1.1F;
        upDy += Math.abs(Mth.cos(c)) * 1.5F * w + breath * 0.35F * idleK;
        upDx += Mth.sin(c) * 0.8F * w + shift * 0.4F * idleK;

        // hunting: the fists come up in front of the body
        if (g.isAggressive()) {
            rightArm.xRot -= 0.45F;
            leftArm.xRot -= 0.45F;
            rightArm.yRot -= 0.1F;
            leftArm.yRot += 0.1F;
        }

        int tick = g.actTick();
        int type = g.actType();
        if (tick > 0 && type > 0) {
            as = tick + frac;
            ahit = MobAction.hit(true, type);
            aend = MobAction.end(true, type);
            if (type == MobAction.G_SLAM) golemSlam();
            else if (type == MobAction.G_UPPER) golemUpper();
            else if (type == MobAction.G_JUMP) golemJump();
            else golemHook(type == MobAction.G_HOOK_R ? 1F : -1F);
            if (impact()) { // the whole body shudders on impact
                body.zRot += Mth.sin(age * 3.1F) * 0.03F;
                upDx += Mth.sin(age * 2.7F) * 0.3F;
            }
        }

        if (hurt > 0F) { // a heavy body barely flinches: a short jolt back
            body.xRot -= 0.12F * hurt;
            head.xRot -= 0.12F * hurt;
            rightArm.zRot += 0.12F * hurt;
            leftArm.zRot -= 0.12F * hurt;
            upDy -= 0.6F * hurt;
        }
    }

    /** Both fists go high over the head, the body rears back, then everything crashes down in front. */
    private void golemSlam() {
        float br = rightArm.xRot, bl = leftArm.xRot;
        rightArm.xRot = br + a(-2.65F - br, -1.05F - br);
        leftArm.xRot = bl + a(-2.65F - bl, -1.05F - bl);
        float ry = rightArm.yRot, ly = leftArm.yRot, rz = rightArm.zRot, lz = leftArm.zRot;
        rightArm.yRot = ry + a(-ry, -ry);
        leftArm.yRot = ly + a(-ly, -ly);
        // the fists come together over the head and in front on the ground
        rightArm.zRot = rz + a(0.15F - rz, -0.2F - rz);
        leftArm.zRot = lz + a(-0.15F - lz, 0.2F - lz);
        body.xRot += a(-0.25F, 0.5F);
        head.xRot += a(0.05F, -0.35F);
        upDy += a(-1.2F, 2.2F);
        rightLeg.xRot += a(0.1F, -0.25F);
        leftLeg.xRot += a(-0.05F, 0.2F);
        rightLeg.zRot += a(0F, 0.1F);
        leftLeg.zRot -= a(0F, 0.1F);
    }

    /**
     * A hook (side 1 = right fist, -1 = left): the punching shoulder is drawn back and the fist out to the side, then
     * the whole upper body whips round and the fist sweeps across in front; the other arm pulls back, the opposite
     * foot steps in.
     */
    private void golemHook(float side) {
        boolean right = side > 0F;
        ModelPart hit = right ? rightArm : leftArm;
        ModelPart other = right ? leftArm : rightArm;
        ModelPart front = right ? leftLeg : rightLeg;
        ModelPart back = right ? rightLeg : leftLeg;
        body.yRot += side * a(0.45F, -0.55F);
        body.xRot += a(-0.03F, 0.15F);
        body.zRot += side * a(-0.04F, 0.07F);
        head.yRot += side * a(-0.4F, 0.48F);
        float hx = hit.xRot, hy = hit.yRot, hz = hit.zRot;
        hit.xRot = hx + a(-1.2F - hx, -1.6F - hx);
        hit.yRot = hy + side * a(0.75F - side * hy, -0.25F - side * hy);
        hit.zRot = hz + a(-hz, -hz);
        float ox = other.xRot;
        other.xRot = ox + a(-0.9F - ox, -0.1F - ox);
        front.xRot += a(0.05F, -0.35F);
        back.xRot += a(-0.05F, 0.25F);
        upDx += side * a(-0.8F, 1.0F);
        upDy += a(0.3F, 0.8F);
    }

    /**
     * The jump attack: a deep crouch with the arms swung back, then in the air the arms go high over the head and the
     * legs tuck, and it comes down fists first (the landing hold and slow rise as in the slam).
     */
    private void golemJump() {
        float s = as;
        int launch = MobAction.G_JUMP_LAUNCH;
        float crouch = smooth(s / launch) * (1F - smooth((s - launch) / 3F));
        float air = s < ahit ? smooth((s - launch) / 4F) : 0F;
        float fall = s < ahit ? smooth((s - launch - 8F) / 8F) : 0F;
        float land = 0F;
        if (s >= ahit) {
            int held = ahit + MobAction.HOLD + 1;
            land = s < held ? 1F : 1F - smooth((s - held) / (aend - held));
        }
        // arms: swung back in the crouch, over the head in the air, slammed down on the ground at the landing
        float airArm = lerp(-2.9F, -2.4F, fall);
        rightArm.xRot = lerp(lerp(lerp(rightArm.xRot, 0.7F, crouch), airArm, air), -1.0F, land);
        leftArm.xRot = lerp(lerp(lerp(leftArm.xRot, 0.7F, crouch), airArm, air), -1.0F, land);
        rightArm.zRot += 0.15F * air - 0.2F * land;
        leftArm.zRot -= 0.15F * air - 0.2F * land;
        body.xRot += 0.4F * crouch - 0.15F * air + 0.1F * fall * air + 0.55F * land;
        head.xRot += -0.25F * crouch + 0.1F * air - 0.35F * land;
        upDy += 3.2F * crouch - 1.2F * air + 3.0F * land;
        // legs tucked in the air (one forward, one back), wide apart at the landing
        rightLeg.xRot += -0.7F * air + 0.2F * crouch;
        leftLeg.xRot += 0.35F * air - 0.2F * crouch;
        rightLeg.zRot += 0.15F * land;
        leftLeg.zRot -= 0.15F * land;
    }

    /** The uppercut: a deep dip with the right fist low, then the whole body rises and the fist drives up. */
    private void golemUpper() {
        float rx = rightArm.xRot, lx = leftArm.xRot;
        rightArm.xRot = rx + a(0.1F - rx, -2.3F - rx);
        rightArm.yRot += a(0.25F, -0.1F);
        rightArm.zRot += a(0.1F, -0.15F);
        leftArm.xRot = lx + a(-0.8F - lx, -0.3F - lx);
        body.xRot += a(0.35F, -0.2F);
        body.yRot += a(0.35F, -0.25F);
        head.xRot += a(-0.3F, 0.15F);
        head.yRot += a(-0.3F, 0.2F);
        upDy += a(2.2F, -1.6F);
        rightLeg.xRot += a(-0.3F, 0.1F);
        leftLeg.xRot += a(0.2F, -0.1F);
    }

    // ---- Sorceress --------------------------------------------------------------------------------------------------
    private void witch(AmethystWitch wi, float w, float c, float age, float frac, float hurt) {
        float idleK = 1F - Mth.clamp(w * 2F, 0F, 1F);
        float sway = Mth.sin(age * 0.05F);
        float shift = Mth.sin(age * 0.03F);

        // she hovers a little when standing and bobs lightly when walking
        allDy += Mth.sin(age * 0.06F) * 0.6F * idleK - 0.3F;
        upDy += Math.abs(Mth.cos(c)) * 1.0F * w;
        upDx += Mth.sin(c) * 0.5F * w;

        // robe and hat sway, a lean into the walk, hips rolling, head nodding
        body.zRot += sway * 0.03F + Mth.sin(c) * 0.05F * w;
        head.zRot += sway * 0.04F - Mth.sin(c) * 0.05F * w;
        head.xRot += Mth.cos(2F * c) * 0.06F * w - 0.05F * w;
        body.xRot += 0.10F * w;
        body.yRot += Mth.cos(c) * 0.10F * w + shift * 0.04F * idleK;
        head.yRot -= Mth.cos(c) * 0.10F * w;
        rightLeg.xRot = rightLeg.xRot * 0.8F + shift * 0.03F * idleK;
        leftLeg.xRot = leftLeg.xRot * 0.8F - shift * 0.03F * idleK;

        // hands held in front of the chest (fully when standing, less while walking)
        float hold = idleK + 0.35F * (1F - idleK);
        rightArm.xRot = lerp(rightArm.xRot, -0.6F + sway * 0.03F, hold);
        leftArm.xRot = lerp(leftArm.xRot, -0.7F, hold);
        rightArm.yRot = lerp(rightArm.yRot, -0.25F, hold);
        leftArm.yRot = lerp(leftArm.yRot, 0.25F, hold);
        rightArm.zRot = 0F;
        leftArm.zRot = 0F;

        float tipExtra = 0F;
        int tick = wi.actTick();
        int type = wi.actType();
        if (tick > 0 && type > 0) {
            as = tick + frac;
            ahit = MobAction.hit(false, type);
            aend = MobAction.end(false, type);
            float gather = as < ahit - MobAction.SNAP ? smooth(as / (ahit - MobAction.SNAP)) : 0F;
            float tremble = Mth.sin(age * 0.9F) * 0.05F * gather;
            if (type == MobAction.W_CAST_TWO) {
                // both hands rise in front and gather the spell, then thrust it out when the bolt leaves
                float br = rightArm.xRot, bl = leftArm.xRot;
                rightArm.xRot = br + a(-1.45F - br, -1.8F - br) + tremble;
                leftArm.xRot = bl + a(-1.45F - bl, -1.8F - bl) - tremble;
                rightArm.yRot += a(0.10F, 0.22F);
                leftArm.yRot -= a(0.10F, 0.22F);
                body.xRot += a(-0.14F, 0.14F);
                head.xRot += a(-0.16F, 0.0F);
                allDy += a(-1.6F, -0.6F);
                tipExtra = a(-0.35F, 0.55F);
            } else if (type == MobAction.W_CAST_ONE) {
                // the right hand is raised out to the side and gathers the spell, then flings it across at the
                // target (not straight up: there the big hat would hide the hand)
                float br = rightArm.xRot, by = rightArm.yRot;
                rightArm.xRot = br + a(-1.9F - br, -1.5F - br) + tremble;
                rightArm.yRot = by + a(0.65F - by, -0.15F - by);
                body.yRot += a(0.25F, -0.22F);
                body.xRot += a(-0.1F, 0.14F);
                head.yRot += a(-0.2F, 0.18F);
                head.xRot += a(-0.15F, 0.0F);
                allDy += a(-1.0F, -0.4F);
                tipExtra = a(-0.3F, 0.6F);
            } else if (type == MobAction.W_SPLIT) {
                // the split: she rises with her arms spread wide, and flings them open when the illusions appear
                rightArm.xRot = lerp(rightArm.xRot, -0.4F, a(1F, 1F));
                leftArm.xRot = lerp(leftArm.xRot, -0.4F, a(1F, 1F));
                rightArm.yRot = lerp(rightArm.yRot, 0F, a(1F, 1F));
                leftArm.yRot = lerp(leftArm.yRot, 0F, a(1F, 1F));
                rightArm.zRot += a(1.0F, 1.7F) + tremble;
                leftArm.zRot -= a(1.0F, 1.7F) + tremble;
                body.xRot += a(-0.12F, -0.05F);
                head.xRot += a(-0.3F, 0.05F);
                allDy += a(-1.8F, -1.0F);
                tipExtra = a(-0.45F, 0.5F);
            } else {
                // the palm burst: the right hand pulls back to the side, then shoves forward with the whole body
                float br = rightArm.xRot, by = rightArm.yRot;
                rightArm.xRot = br + a(-0.9F - br, -1.6F - br);
                rightArm.yRot = by + a(0.5F - by, -0.1F - by);
                float bl = leftArm.xRot;
                leftArm.xRot = bl + a(-0.8F - bl, -0.3F - bl);
                body.yRot += a(0.35F, -0.3F);
                body.xRot += a(-0.05F, 0.2F);
                head.yRot += a(-0.3F, 0.25F);
                leftLeg.xRot += a(0F, -0.35F);
                rightLeg.xRot += a(0F, 0.2F);
                upDx += a(-0.5F, 0.6F);
                tipExtra = a(-0.2F, 0.45F);
            }
        }

        if (hurt > 0F) { // she is thrown back: body and head snap back, arms fly out, she lifts a little
            body.xRot -= 0.3F * hurt;
            head.xRot -= 0.25F * hurt;
            rightArm.zRot += 0.45F * hurt;
            leftArm.zRot -= 0.45F * hurt;
            rightArm.xRot = lerp(rightArm.xRot, -0.2F, hurt);
            leftArm.xRot = lerp(leftArm.xRot, -0.2F, hurt);
            allDy -= 1.0F * hurt;
            tipExtra -= 0.5F * hurt;
        }

        // the bent tip of the hat follows through (flaring back on a wind-up, whipping forward at the strike)
        for (int i = 0; i < 3; i++) {
            if (tips[i] == null) continue;
            float lag = i * 0.7F;
            tips[i].xRot = tipRest[i][0] + Mth.sin(age * 0.09F - lag) * 0.07F + Mth.sin(c - lag) * 0.12F * w
                    + tipExtra * (1F - i * 0.2F);
            tips[i].yRot = tipRest[i][1];
            tips[i].zRot = tipRest[i][2] + Mth.sin(age * 0.07F - lag + 1.0F) * 0.06F + Mth.cos(c - lag) * 0.08F * w;
        }
    }
}
