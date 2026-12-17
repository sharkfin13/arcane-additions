package com.arcane.additions.mobs.client;

import com.arcane.additions.mobs.AmethystWitch;
import com.arcane.additions.mobs.MossGuardian;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;

/**
 * The body of the Golem (MossGuardian) and the Sorceress (AmethystWitch) (parts built from
 * assets/arcane_additions/forms/*.json). The vanilla HumanoidModel.setupAnim is NOT called: the pose is written here,
 * per mob.
 *
 * Directions: the front of the model is -z; a negative xRot raises an arm or leg forward, a positive xRot of the body
 * leans it forward; positive y is DOWN.
 *
 * Golem: heavy stomping walk (the upper body sinks on every step, twists and rolls), slow breathing and weight shift,
 * fists held low while it hunts, and the slam: both fists go up over the head (wind-up), come down hard (the hit lands
 * then) and the body comes back up, following MossGuardian.slamTick().
 * Sorceress: hovers, robe and head sway, hat tip follows through, hands held in front of the chest; the cast follows
 * AmethystWitch.castTick(): she rises and gathers the spell with both hands (trembling), thrusts it out when the bolt
 * leaves, and lowers her arms again.
 */
public class FormMobModel<T extends Mob> extends HumanoidModel<T> {
    private final ModelPart[] parts;
    private final float[][] home;
    private final ModelPart[] tips = new ModelPart[3];
    private final float[][] tipRest = new float[3][3];
    private float upDx, upDy, allDy;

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

    /**
     * One action over s ticks: 0 at the start, eases to wind at tick fire, snaps to strike at tick settle, and
     * eases back to 0 at tick end.
     */
    private static float phase(float s, float fire, float settle, float end, float wind, float strike) {
        if (s < fire) return lerp(0F, wind, smooth(s / fire));
        if (s < settle) return lerp(wind, strike, easeOut((s - fire) / (settle - fire)));
        return lerp(strike, 0F, smooth((s - settle) / (end - settle)));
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
        if (mob instanceof MossGuardian g) {
            golem(g, w, c, age, frac);
        } else if (mob instanceof AmethystWitch wi) {
            witch(wi, w, c, age, frac);
        }

        for (int i = 0; i < parts.length; i++) {
            parts[i].x = home[i][0];
            parts[i].y = home[i][1] + allDy;
            parts[i].z = home[i][2];
            if (i < 4) { // head, body and arms ride on the bounce; the legs stay on the ground
                parts[i].x += upDx;
                parts[i].y += upDy;
            }
        }
        this.hat.copyFrom(this.head);
    }

    // ---- Golem ------------------------------------------------------------------------------------------------------
    private void golem(MossGuardian g, float w, float c, float age, float frac) {
        float idleK = 1F - Mth.clamp(w * 3F, 0F, 1F);
        float breath = Mth.sin(age * 0.07F);
        float shift = Mth.sin(age * 0.03F);

        // heavy, wide stance, slow breathing and a weight shift from one leg to the other
        body.xRot += 0.03F + breath * 0.015F + 0.10F * w;
        head.xRot -= 0.03F + 0.08F * w;
        rightArm.zRot += 0.10F + breath * 0.03F + Math.abs(Mth.sin(c)) * 0.10F * w;
        leftArm.zRot -= 0.10F + breath * 0.03F + Math.abs(Mth.sin(c)) * 0.10F * w;
        rightLeg.zRot += 0.04F;
        leftLeg.zRot -= 0.04F;
        rightArm.xRot *= 0.75F;
        leftArm.xRot *= 0.75F;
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
        head.xRot += Mth.cos(2F * c) * 0.06F * w;
        rightLeg.xRot *= 1.1F;
        leftLeg.xRot *= 1.1F;
        upDy += Math.abs(Mth.cos(c)) * 1.8F * w + breath * 0.35F * idleK;
        upDx += Mth.sin(c) * 1.0F * w + shift * 0.4F * idleK;

        // hunting: the fists are held low in front of the body
        if (g.isAggressive()) {
            rightArm.xRot -= 0.35F;
            leftArm.xRot -= 0.35F;
            rightArm.yRot -= 0.08F;
            leftArm.yRot += 0.08F;
        }

        int tick = g.slamTick();
        if (tick > 0) {
            float s = tick + frac;
            int hit = MossGuardian.SLAM_HIT;
            int end = MossGuardian.SLAM_END;
            // both fists go up over the head, then come down hard
            float baseR = rightArm.xRot;
            float baseL = leftArm.xRot;
            rightArm.xRot = baseR + phase(s, hit, hit + 4, end, -2.6F - baseR, -0.15F - baseR);
            leftArm.xRot = baseL + phase(s, hit, hit + 4, end, -2.6F - baseL, -0.15F - baseL);
            rightArm.zRot += phase(s, hit, hit + 4, end, -0.10F, 0.05F);
            leftArm.zRot -= phase(s, hit, hit + 4, end, -0.10F, 0.05F);
            body.xRot += phase(s, hit, hit + 4, end, -0.22F, 0.42F);
            head.xRot += phase(s, hit, hit + 4, end, -0.20F, 0.28F);
            upDy += phase(s, hit, hit + 4, end, -2.5F, 4.0F);
            rightLeg.xRot += phase(s, hit, hit + 4, end, 0.15F, -0.30F);
            leftLeg.xRot += phase(s, hit, hit + 4, end, -0.15F, 0.25F);
            // the ground shakes it for a moment after the strike
            if (s > hit) {
                float shake = Math.max(0F, 1F - (s - hit) / 8F);
                body.zRot += Mth.sin(age * 2.2F) * 0.04F * shake;
            }
        }
    }

    // ---- Sorceress --------------------------------------------------------------------------------------------------
    private void witch(AmethystWitch wi, float w, float c, float age, float frac) {
        float idleK = 1F - Mth.clamp(w * 2F, 0F, 1F);
        float sway = Mth.sin(age * 0.05F);
        float shift = Mth.sin(age * 0.03F);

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

        float castExtra = 0F;
        int tick = wi.castTick();
        if (tick > 0) {
            float s = tick + frac;
            int fire = AmethystWitch.CAST_FIRE;
            int end = AmethystWitch.CAST_END;
            float gather = s < fire ? smooth(s / fire) : 0F;
            float tremble = Mth.sin(age * 0.9F) * 0.05F * gather;
            // both hands rise in front and gather the spell, then thrust it out when the bolt leaves
            float baseR = rightArm.xRot;
            float baseL = leftArm.xRot;
            rightArm.xRot = baseR + phase(s, fire, fire + 3, end, -1.45F - baseR, -1.8F - baseR) + tremble;
            leftArm.xRot = baseL + phase(s, fire, fire + 3, end, -1.45F - baseL, -1.8F - baseL) - tremble;
            rightArm.yRot += phase(s, fire, fire + 3, end, 0.10F, 0.22F);
            leftArm.yRot -= phase(s, fire, fire + 3, end, 0.10F, 0.22F);
            body.xRot += phase(s, fire, fire + 3, end, -0.14F, 0.12F);
            head.xRot += phase(s, fire, fire + 3, end, -0.16F, 0.06F);
            allDy += phase(s, fire, fire + 3, end, -1.6F, -0.6F);
            castExtra = phase(s, fire, fire + 3, end, -0.35F, 0.55F);
        }

        // the bent tip of the hat follows through (flaring back while she gathers, whipping forward at the bolt)
        for (int i = 0; i < 3; i++) {
            if (tips[i] == null) continue;
            float lag = i * 0.7F;
            tips[i].xRot = tipRest[i][0] + Mth.sin(age * 0.09F - lag) * 0.07F + Mth.sin(c - lag) * 0.12F * w
                    + castExtra * (1F - i * 0.2F);
            tips[i].yRot = tipRest[i][1];
            tips[i].zRot = tipRest[i][2] + Mth.sin(age * 0.07F - lag + 1.0F) * 0.06F + Mth.cos(c - lag) * 0.08F * w;
        }
    }
}
