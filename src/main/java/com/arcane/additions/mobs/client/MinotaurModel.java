package com.arcane.additions.mobs.client;

import com.arcane.additions.ArcaneAdditions;
import com.arcane.additions.mobs.LabyrinthMinotaur;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;

import java.util.HashMap;
import java.util.Map;

import static com.arcane.additions.mobs.client.Bones.lerp;
import static com.arcane.additions.mobs.client.Bones.pos;
import static com.arcane.additions.mobs.client.Bones.rot;
import static com.arcane.additions.mobs.client.Bones.smooth;

/**
 * All motion of the Labyrinth Minotaur is computed here from its walk speed and its attack state, so that it
 * always matches what the boss is really doing (stride follows its speed, the slam and sweep follow the damage
 * ticks, ...). Arms, forearms and the axe are also low-pass filtered, so they lag behind the body a little and
 * overshoot when it stops: everything flows into everything else instead of snapping between poses.
 * Sign convention (model space, front is -Z, the boss's right hand is +X): a positive X rotation swings a hanging
 * limb forward and leans an upright part backward; a positive Y rotation turns a part to the boss's left.
 */
public class MinotaurModel extends GeoModel<LabyrinthMinotaur> {
    private static final ResourceLocation MODEL = new ResourceLocation(ArcaneAdditions.MODID, "geo/labyrinth_minotaur.geo.json");
    private static final ResourceLocation TEXTURE = new ResourceLocation(ArcaneAdditions.MODID, "textures/entity/labyrinth_minotaur.png");
    private static final ResourceLocation ANIMATION = new ResourceLocation(ArcaneAdditions.MODID, "animations/labyrinth_minotaur.animation.json");

    // per-entity filter memory: [0]=last time, [1..] filtered values
    private static final int N = 9;
    private final Map<Long, float[]> memo = new HashMap<>();

    @Override
    public ResourceLocation getModelResource(LabyrinthMinotaur animatable) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(LabyrinthMinotaur animatable) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(LabyrinthMinotaur animatable) {
        return ANIMATION;
    }

    private static float seg(float t, float a, float b) {
        return Mth.clamp((t - a) / (b - a), 0.0F, 1.0F);
    }

    private static float ease(float q) {
        return q * q * (3.0F - 2.0F * q);
    }

    @Override
    public void setCustomAnimations(LabyrinthMinotaur e, long instanceId, AnimationState<LabyrinthMinotaur> animationState) {
        super.setCustomAnimations(e, instanceId, animationState);

        CoreGeoBone root = this.getAnimationProcessor().getBone("root");
        CoreGeoBone legL = this.getAnimationProcessor().getBone("leg_l");
        CoreGeoBone legR = this.getAnimationProcessor().getBone("leg_r");
        CoreGeoBone body = this.getAnimationProcessor().getBone("body");
        CoreGeoBone torso = this.getAnimationProcessor().getBone("torso");
        CoreGeoBone head = this.getAnimationProcessor().getBone("head");
        CoreGeoBone armL = this.getAnimationProcessor().getBone("arm_l");
        CoreGeoBone armR = this.getAnimationProcessor().getBone("arm_r");
        CoreGeoBone foreL = this.getAnimationProcessor().getBone("forearm_l");
        CoreGeoBone foreR = this.getAnimationProcessor().getBone("forearm_r");
        CoreGeoBone axe = this.getAnimationProcessor().getBone("axe");
        CoreGeoBone axeHead = this.getAnimationProcessor().getBone("axe_head");
        CoreGeoBone hornL = this.getAnimationProcessor().getBone("horn_l");
        CoreGeoBone hornR = this.getAnimationProcessor().getBone("horn_r");

        float pt = animationState.getPartialTick();
        float t = e.tickCount + pt;
        boolean alive = e.isAlive() && e.deathTime == 0;
        float s = alive ? Math.min(1.0F, e.walkAnimation.speed(pt)) : 0.0F;
        float p = e.walkAnimation.position(pt);
        float charge = e.chargeBlend(pt);
        float stun = e.stunBlend(pt);
        float roar = e.roarBlend(pt);
        int state = e.getState();
        float inState = e.getStateTicks() + pt;
        float gait = Mth.cos(p * 0.55F);
        boolean enraged = e.isEnraged();

        // ---- locomotion ----
        float stride = 1.05F * s * (1.0F + 0.45F * charge);
        float legRx = gait * stride;
        float legLx = -gait * stride;
        float bodyY = Math.abs(gait) * 1.4F * s * (1.0F + charge);
        float bodyYaw = 0.0F;
        float torsoX = -0.55F * charge;
        float torsoY = gait * 0.16F * s;
        float torsoZ = Mth.sin(p * 0.55F) * 0.035F * s;

        // ---- idle breathing ----
        float breathe = Mth.sin(t * 0.09F);
        torsoX += breathe * 0.015F;
        bodyY += breathe * 0.25F * (1.0F - s);

        // ---- arms: they swing against the legs ----
        float armRx = 0.2F - gait * 0.35F * s;
        float armRy = 0.0F;
        float armLx = gait * 0.5F * s;
        float armLz = -0.05F - breathe * 0.012F;
        float armRz = 0.05F + breathe * 0.012F;
        float foreRx = 0.12F;
        float foreLx = 0.15F;
        float axeTotal = -0.5F + gait * 0.12F * s; // held ready, leaning forward; attacks override this
        float axeZ = -0.18F; // the axe leans a little outward
        float axeSpin = -0.7F; // and is turned around its haft so its blades show from the front

        float headX = 0.0F;

        // ---- charge: lean into it, horns forward, axe trailing ----
        if (charge > 0.001F) {
            headX -= 0.38F * charge;
            armRx = lerp(armRx, -0.75F, charge);
            armLx = lerp(armLx, -0.9F, charge);
            foreRx = lerp(foreRx, 0.2F, charge);
            axeTotal = lerp(axeTotal, 1.0F, charge);
            bodyY += 0.6F * charge;
        }

        // ---- roar: chest out, head back, arms flung wide ----
        if (roar > 0.001F) {
            headX += 0.75F * roar;
            torsoX += 0.3F * roar;
            armRx = lerp(armRx, 1.4F, roar);
            armLx = lerp(armLx, 1.4F, roar);
            armRz += 0.5F * roar;
            armLz -= 0.5F * roar;
            axeTotal = lerp(axeTotal, 0.3F, roar);
            torsoZ += Mth.sin(t * 2.4F) * 0.03F * roar;
        }

        // ---- stun: dazed, head hanging, swaying ----
        if (stun > 0.001F) {
            headX -= 0.7F * stun;
            torsoX -= 0.3F * stun;
            torsoZ += Mth.sin(t * 0.25F) * 0.09F * stun;
            armRx = lerp(armRx, 0.1F, stun);
            armLx = lerp(armLx, 0.0F, stun);
            axeTotal = lerp(axeTotal, 0.25F, stun);
            bodyY -= 1.6F * stun;
            legRx += 0.25F * stun;
            legLx += 0.25F * stun;
        }

        // ---- the overhead axe slam, keyed to its timeline (damage lands at tick 25 of 40) ----
        if (state == LabyrinthMinotaur.SLAM) {
            float u = inState / LabyrinthMinotaur.SLAM_LENGTH;
            float a, f, tot, tx, hx, dip, al;
            if (u < 0.45F) {
                float k = smooth(u / 0.45F);
                a = lerp(0.2F, 2.9F, k);
                f = lerp(0.12F, 0.5F, k);
                tot = lerp(-0.5F, 0.7F, k);
                tx = lerp(0.0F, 0.32F, k);
                hx = lerp(0.0F, 0.25F, k);
                al = lerp(0.0F, 0.7F, k);
                dip = 0.0F;
            } else if (u < 0.58F) {
                a = 2.9F + Mth.sin(t * 2.0F) * 0.03F;
                f = 0.5F;
                tot = 0.7F;
                tx = 0.32F;
                hx = 0.25F;
                al = 0.7F;
                dip = 0.0F;
            } else if (u < 0.72F) {
                float k = (u - 0.58F) / 0.14F;
                k = k * k; // fast, accelerating strike
                a = lerp(2.9F, 0.15F, k);
                f = lerp(0.5F, 0.1F, k);
                tot = lerp(0.7F, -1.2F, k);
                tx = lerp(0.32F, -0.55F, k);
                hx = lerp(0.25F, -0.35F, k);
                al = lerp(0.7F, -0.5F, k);
                dip = lerp(0.0F, 1.8F, k);
            } else {
                float k = smooth((u - 0.82F) / 0.18F); // the axe stays in the ground for a moment, then is lifted
                a = lerp(0.15F, 0.2F, k);
                f = lerp(0.1F, 0.12F, k);
                tot = lerp(-1.2F, -0.5F, k);
                tx = lerp(-0.55F, 0.0F, k);
                hx = lerp(-0.35F, 0.0F, k);
                al = lerp(-0.5F, 0.0F, k);
                dip = lerp(1.8F, 0.0F, k);
            }
            armRx = a;
            foreRx = f;
            axeTotal = tot;
            torsoX += tx;
            headX += hx;
            armLx = al;
            bodyY -= dip;
            float w = u < 0.3F ? 1.0F - u / 0.3F : (u < 0.82F ? 0.0F : smooth((u - 0.82F) / 0.18F));
            axeZ = -0.18F * w;
            axeSpin = -0.7F * w;
        }

        // ---- the sweep (same timing as the Epic Fight one). Coil: sink deep with the weight back, the upper body wound
        // far to the right, the axe raised behind, the left hand pointing at the target (trembling with the strain).
        // Release (hits at ticks 17-24): body first, the arm trails and then catches up (a whip), a lunge forward.
        // Follow-through past the left. Enraged: the swing carries on into a full spin (hits at ticks 26-38). ----
        float spin = 0.0F;
        float bodyZ = 0.0F;
        if (state == LabyrinthMinotaur.SWEEP) {
            float st = inState;
            float coil = smooth(seg(st, 2.0F, 12.5F));
            float whip = ease(seg(st, 17.0F, 24.0F));
            float follow = smooth(seg(st, 24.0F, 26.5F));
            float tremble = (st > 10.0F && st < 17.0F) ? Mth.sin(t * 3.7F) * 0.03F : 0.0F;
            float yawS = lerp(0.0F, -1.25F, coil);
            yawS = lerp(yawS, 1.45F, whip) + 0.3F * follow;
            float back; // 1 = back to the standing pose
            if (!enraged) {
                back = smooth(seg(st, 32.0F, 48.0F));
            } else {
                spin = (float) (Math.PI * 2.0) * smooth(seg(st, 26.0F, 38.0F));
                back = smooth(seg(st, 40.0F, 48.0F));
            }
            yawS = lerp(yawS, 0.0F, back);
            float act = smooth(seg(st, 0.0F, 8.0F)) * (1.0F - back);
            // the arm trails behind the turning body in the release, then catches up and overshoots a little
            float lag = lerp(-0.55F, 0.0F, smooth(seg(st, 17.0F, 23.0F))) * coil
                    + Mth.sin(seg(st, 22.0F, 30.0F) * Mth.PI) * 0.25F;
            float spinOut = enraged ? Mth.sin(seg(st, 26.0F, 38.0F) * Mth.PI) : 0.0F; // arms flung out in the spin

            bodyYaw = yawS * 0.45F * act;
            torsoY += yawS * 0.55F * act;
            torsoX += (0.08F * coil - 0.28F * whip) * act;
            bodyY -= (2.4F * coil + 0.4F * whip + 0.6F * spinOut) * act;
            bodyZ = (1.0F * coil - 2.8F * whip + 1.2F * spinOut) * act;
            armRx = lerp(armRx, lerp(1.9F, 1.45F, whip), act);
            armRy = (lag + tremble) * act;
            armRz = lerp(armRz, -0.1F - 0.2F * spinOut, act);
            foreRx = lerp(foreRx, lerp(0.6F, 0.04F, ease(seg(st, 17.0F, 21.0F))), act);
            armLx = lerp(armLx, lerp(1.35F, 0.35F, whip), act);
            armLz = lerp(armLz, lerp(-0.1F, -1.0F, whip) - 0.2F * spinOut, act);
            axeTotal = lerp(axeTotal, -1.5F, act);
            axeZ = lerp(axeZ, 0.0F, act);
            axeSpin = lerp(axeSpin, 1.5708F, act); // blades flat, edge leading
            legRx = lerp(legRx, lerp(-0.5F, -0.7F, whip), act);
            legLx = lerp(legLx, lerp(0.45F, 0.8F, whip), act);
            headX += (0.15F * coil - 0.05F * whip) * act;
        }

        // ---- head: look where the boss looks ----
        float pitch = -Mth.lerp(pt, e.xRotO, e.getXRot()) * Mth.DEG_TO_RAD;
        float yaw = Mth.wrapDegrees(-Mth.rotLerp(pt, e.yHeadRotO, e.yHeadRot) + Mth.rotLerp(pt, e.yBodyRotO, e.yBodyRot)) * Mth.DEG_TO_RAD;
        yaw = Mth.clamp(yaw, -1.0F, 1.0F);
        float headY = yaw - (torsoY + bodyYaw) * 0.8F;
        headX += pitch * (1.0F - 0.6F * charge) - torsoX * 0.5F;
        headX += Mth.sin(t * 0.05F) * 0.02F;

        if (!alive) {
            // limp when dying
            armRx = 0.0F;
            armLx = 0.0F;
            foreRx = 0.0F;
            axeTotal = 0.0F;
        }

        // ---- filter arms, forearm and axe: lag + settle. Crisp during attacks so they stay in time with the hits ----
        float[] m = this.memo.computeIfAbsent(instanceId, k -> new float[N + 1]);
        boolean first = m[0] == 0.0F;
        float dt = first ? 0.0F : Mth.clamp(t - m[0], 0.0F, 3.0F);
        m[0] = t + 1.0E-3F;
        boolean attacking = state == LabyrinthMinotaur.SLAM || state == LabyrinthMinotaur.SWEEP;
        float rate = attacking ? 3.5F : 0.55F;
        float kf = 1.0F - (float) Math.exp(-rate * dt);
        float[] tgt = {armRx, armRy, armRz, armLx, armLz, foreRx, axeTotal, axeZ, axeSpin};
        for (int i = 0; i < tgt.length; i++) {
            if (first) m[i + 1] = tgt[i];
            else m[i + 1] += (tgt[i] - m[i + 1]) * kf;
        }
        armRx = m[1];
        armRy = m[2];
        armRz = m[3];
        armLx = m[4];
        armLz = m[5];
        foreRx = m[6];
        axeTotal = m[7];
        axeZ = m[8];
        axeSpin = m[9];

        rot(legR, legRx, 0.0F, 0.0F);
        rot(legL, legLx, 0.0F, 0.0F);
        rot(root, 0.0F, spin, 0.0F);
        pos(body, Mth.sin(t * 3.0F) * 0.5F * roar, bodyY, bodyZ);
        rot(body, 0.0F, bodyYaw, 0.0F);
        rot(torso, torsoX, torsoY, torsoZ);
        rot(head, headX, headY, 0.0F);
        rot(armR, armRx, armRy, armRz);
        rot(armL, armLx, 0.0F, armLz);
        rot(foreR, foreRx, 0.0F, 0.0F);
        rot(foreL, foreLx, 0.0F, 0.0F);
        rot(axe, axeTotal - (armRx + foreRx), 0.0F, axeZ);
        rot(axeHead, 0.0F, axeSpin, 0.0F);
        // the horns lag a little behind the head: they whip when it turns fast
        rot(hornL, 0.0F, 0.0F, -0.04F * Mth.sin(t * 0.07F));
        rot(hornR, 0.0F, 0.0F, 0.04F * Mth.sin(t * 0.07F + 1.0F));
    }
}
