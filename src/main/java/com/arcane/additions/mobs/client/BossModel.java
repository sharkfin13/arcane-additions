package com.arcane.additions.mobs.client;

import com.arcane.additions.ArcaneAdditions;
import com.arcane.additions.mobs.BossMob;
import com.arcane.additions.mobs.DragerionBoss;
import com.arcane.additions.mobs.MuscleBoss;
import com.arcane.additions.mobs.PigBobBoss;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;

import static com.arcane.additions.mobs.client.Bones.lerp;
import static com.arcane.additions.mobs.client.Bones.pos;
import static com.arcane.additions.mobs.client.Bones.rot;

/**
 * Model and motion of the three bosses, computed from walk speed and attack state (same timing as the damage ticks).
 * Model space: front is -Z. A positive X rotation swings a hanging limb forward, lifts a part that points forward and
 * lowers one that points backward.
 */
public class BossModel<T extends BossMob> extends GeoModel<T> {
    private final ResourceLocation model, texture, angry, animation;

    public BossModel(String name, boolean hasAngry) {
        this.model = id("geo/" + name + ".geo.json");
        this.texture = id("textures/entity/" + name + ".png");
        this.angry = hasAngry ? id("textures/entity/" + name + "_angry.png") : this.texture;
        this.animation = id("animations/" + name + ".animation.json");
    }

    private static ResourceLocation id(String path) {
        return new ResourceLocation(ArcaneAdditions.MODID, path);
    }

    @Override
    public ResourceLocation getModelResource(T e) {
        return model;
    }

    @Override
    public ResourceLocation getTextureResource(T e) {
        return e.isEnraged() ? angry : texture;
    }

    @Override
    public ResourceLocation getAnimationResource(T e) {
        return animation;
    }

    private CoreGeoBone bone(String name) {
        return this.getAnimationProcessor().getBone(name);
    }

    /** 0 to 1 between tick a and tick b, eased. */
    private static float seg(float t, float a, float b) {
        return Bones.smooth((t - a) / (b - a));
    }

    /** Rises over a..b, holds, falls over c..d. */
    private static float env(float t, float a, float b, float c, float d) {
        return seg(t, a, b) * (1.0F - seg(t, c, d));
    }

    @Override
    public void setCustomAnimations(T e, long instanceId, AnimationState<T> state) {
        super.setCustomAnimations(e, instanceId, state);
        float pt = state.getPartialTick();
        float age = e.tickCount + pt;
        float walk = e.deathTime == 0 ? Math.min(1.0F, e.walkAnimation.speed(pt)) : 0.0F;
        float gait = Mth.cos(e.walkAnimation.position(pt) * 0.55F) * walk;
        int action = e.getAction();
        float t = e.getActionTicks() + pt;
        float headY = Mth.clamp(Mth.wrapDegrees(Mth.rotLerp(pt, e.yBodyRotO, e.yBodyRot)
                - Mth.rotLerp(pt, e.yHeadRotO, e.yHeadRot)) * Mth.DEG_TO_RAD, -0.8F, 0.8F);
        float headX = -Mth.lerp(pt, e.xRotO, e.getXRot()) * Mth.DEG_TO_RAD;
        float breathe = Mth.sin(age * 0.08F);
        if (e instanceof DragerionBoss) dragon(age, gait, walk, action, t, headX, headY, breathe);
        else if (e instanceof PigBobBoss) pig(age, gait, walk, action, t, headX, headY, breathe);
        else if (e instanceof MuscleBoss) muscle(e, age, gait, walk, action, t, headX, headY, breathe);
    }

    private void dragon(float age, float gait, float walk, int action, float t, float headX, float headY, float breathe) {
        float jaw = -0.12F - breathe * 0.05F;
        float bodyX = 0, bodyY = breathe * 0.4F + Math.abs(gait) * 1.2F, bodyZ = 0;
        float wing = 0.06F + breathe * 0.08F, sweep = 0, armR = gait * 0.5F, armL = -gait * 0.5F, legs = 0;
        switch (action) {
            case DragerionBoss.BITE -> {
                float wind = env(t, 0, 11, 12, 15), snap = env(t, 12, 15, 18, 27);
                headX += wind * 0.5F - snap * 0.35F;
                jaw -= wind * 0.6F;
                bodyZ = wind * 3.0F - snap * 7.0F;
            }
            case DragerionBoss.BREATH -> {
                float on = env(t, 6, 20, 60, 70);
                jaw -= on * 0.65F;
                headX -= on * 0.12F;
                bodyZ = -on * 1.5F + on * Mth.sin(t * 2.6F) * 0.4F;
                wing += on * 0.35F;
            }
            case DragerionBoss.METEOR -> {
                float on = env(t, 0, 14, 40, 50);
                headX += on * 0.75F;
                jaw -= on * 0.6F;
                wing += on * 0.75F;
                bodyX += on * 0.15F;
            }
            case DragerionBoss.GUST -> {
                float up = env(t, 0, 16, 16, 19), down = env(t, 17, 20, 24, 34);
                wing += up * 1.0F - down * 0.35F;
                sweep = down * 0.8F;
                bodyX += up * 0.2F - down * 0.1F;
            }
            case DragerionBoss.LEAP -> {
                float crouch = env(t, 0, 10, 11, 14), air = seg(t, 12, 17);
                bodyY -= crouch * 4.0F;
                wing += air * (0.6F + Mth.sin(t * 0.9F) * 0.4F);
                armR += air * 0.7F;
                armL += air * 0.7F;
                legs = -air * 0.6F;
            }
            case DragerionBoss.NOVA -> {
                float charge = env(t, 0, 40, 68, 72), out = env(t, 69, 73, 80, 90);
                headX += out * 0.8F - charge * 0.5F;
                wing += out * 1.0F - charge * 0.2F;
                sweep = -charge * 0.6F;
                jaw -= out * 0.8F;
                bodyY += -charge * 2.0F + charge * Mth.sin(t * 3.0F) * 0.6F + out * 3.0F;
            }
            default -> {
            }
        }
        pos(bone("body"), 0, bodyY, bodyZ);
        rot(bone("body"), bodyX, 0, 0);
        rot(bone("neck"), headX * 0.45F, headY * 0.5F, 0);
        rot(bone("head"), headX * 0.55F, headY * 0.5F, 0);
        rot(bone("jaw"), jaw, 0, 0);
        rot(bone("wing_r"), 0, sweep, wing);
        rot(bone("wing_l"), 0, -sweep, -wing);
        // the mob's right side is -X in the file and +X once loaded
        rot(bone("arm_r"), armR, 0, 0);
        rot(bone("arm_l"), armL, 0, 0);
        rot(bone("leg_r"), -gait * 0.5F + legs, 0, 0);
        rot(bone("leg_l"), gait * 0.5F + legs, 0, 0);
        rot(bone("tail"), 0.05F + breathe * 0.03F, Mth.sin(age * 0.07F) * 0.22F, 0);
        rot(bone("tail2"), 0.0F, Mth.sin(age * 0.07F - 0.9F) * 0.3F, 0);
    }

    private void pig(float age, float gait, float walk, int action, float t, float headX, float headY, float breathe) {
        float bodyX = 0, bodyYaw = 0, bodyY = breathe * 0.25F + Math.abs(gait) * 1.0F;
        float armRx = 0.1F - gait * 0.4F, armRy = 0, armRz = 0.06F, armLx = gait * 0.6F, armLz = -0.06F, sword = -0.15F;
        float cape = -0.06F - walk * 0.5F - breathe * 0.03F;
        switch (action) {
            case PigBobBoss.SLASH -> {
                // right to left, left to right, then overhead
                float a = env(t, 0, 7, 12, 14), b = env(t, 13, 17, 23, 25), c = env(t, 24, 30, 36, 46);
                float swing1 = seg(t, 8, 11), swing2 = seg(t, 18, 21), chop = seg(t, 31, 34);
                armRx = lerp(armRx, 1.4F, Math.max(a, b));
                armRy = a * lerp(-1.3F, 1.2F, swing1) + b * lerp(1.2F, -1.3F, swing2);
                bodyYaw = a * lerp(-0.6F, 0.6F, swing1) + b * lerp(0.6F, -0.6F, swing2);
                armRx = lerp(armRx, lerp(2.9F, 0.5F, chop), c);
                sword = lerp(sword, lerp(0.5F, -0.4F, chop), c);
                armLx = lerp(armLx, lerp(2.4F, 0.6F, chop), c);
                bodyX = c * lerp(0.2F, -0.4F, chop);
            }
            case PigBobBoss.DASH -> {
                float wind = env(t, 0, 12, 15, 17), go = seg(t, 15, 18);
                bodyX = -wind * 0.15F - go * 0.45F;
                armRx = lerp(armRx, -0.8F, wind);
                armRx = lerp(armRx, 1.5F, go);
                armLx = lerp(armLx, -0.8F, go);
                cape -= go * 0.7F;
                bodyY -= wind * 1.5F;
            }
            case PigBobBoss.VORTEX -> {
                float raise = env(t, 0, 14, 48, 52), slam = env(t, 49, 53, 58, 70);
                armRx = lerp(armRx, 3.0F, raise);
                sword = lerp(sword, -1.45F, raise);
                armLz -= raise * 0.9F;
                armRx = lerp(armRx, 0.4F, slam);
                bodyX = raise * 0.15F - slam * 0.5F;
                bodyY -= slam * 2.0F;
                cape -= raise * (0.5F + Mth.sin(t * 1.4F) * 0.15F);
            }
            case PigBobBoss.WAVE -> {
                float up = env(t, 0, 14, 15, 18), down = env(t, 15, 19, 32, 46);
                armRx = lerp(armRx, 2.9F, up);
                armRx = lerp(armRx, 0.5F, down);
                armLx = lerp(armLx, 2.6F, up);
                armLx = lerp(armLx, 0.6F, down);
                sword = lerp(sword, -0.4F, down);
                bodyX = up * 0.25F - down * 0.4F;
            }
            case PigBobBoss.WARP -> bodyY -= env(t, 0, 10, 12, 16) * 4.0F;
            default -> {
            }
        }
        pos(bone("body"), 0, bodyY, 0);
        rot(bone("body"), bodyX, bodyYaw, 0);
        rot(bone("head"), headX - bodyX * 0.6F, headY - bodyYaw * 0.8F, 0);
        rot(bone("arm_r"), armRx, armRy, armRz);
        rot(bone("arm_l"), armLx, 0, armLz);
        rot(bone("sword"), sword, 0, 0);
        rot(bone("cape"), cape, 0, 0);
        rot(bone("leg_r"), -gait * 0.8F, 0, 0);
        rot(bone("leg_l"), gait * 0.8F, 0, 0);
    }

    private void muscle(T e, float age, float gait, float walk, int action, float t, float headX, float headY, float breathe) {
        boolean shy = !e.isEnraged();
        // timid: hands held together in front of the belly
        float calm = (action == BossMob.IDLE ? 1.0F - walk : 0.0F) * (shy ? 1.0F : 0.0F);
        float arm = lerp(gait * 0.6F, 0.35F, calm), fore = lerp(0.2F, 0.75F, calm), in = calm * 0.95F, reach = 0.0F;
        float armR = arm, armL = lerp(-gait * 0.6F, 0.35F, calm), foreR = fore, foreL = fore, spread = 0.04F;
        float bodyX = shy ? -0.06F : -0.12F, bodyYaw = 0, bodyY = breathe * 0.2F + Math.abs(gait);
        float shake = shy && calm > 0.5F ? Mth.sin(age * 1.9F) * 0.012F : 0.0F;
        if (!shy && action == BossMob.IDLE) spread = 0.3F;
        switch (action) {
            case MuscleBoss.SORRY -> {
                float bow = env(t, 0, 12, 18, 22), wind = env(t, 18, 24, 26, 28), hit = env(t, 26, 29, 34, 44);
                bodyX -= bow * 0.9F;
                armR = lerp(armR, -0.9F, wind);
                foreR = lerp(foreR, 1.6F, wind);
                armR = lerp(armR, 1.6F, hit);
                foreR = lerp(foreR, 0.0F, hit);
                bodyYaw = -wind * 0.6F + hit * 0.6F;
                in *= 1.0F - hit;
            }
            case MuscleBoss.FLURRY -> {
                float on = env(t, 4, 14, 44, 56);
                float left = (float) Math.sin((t - 14) * Math.PI / 4.0);
                armR = lerp(armR, 0.9F + Math.max(0, left) * 0.8F, on);
                foreR = lerp(foreR, 1.3F - Math.max(0, left) * 1.3F, on);
                armL = lerp(armL, 0.9F + Math.max(0, -left) * 0.8F, on);
                foreL = lerp(foreL, 1.3F - Math.max(0, -left) * 1.3F, on);
                bodyYaw = left * 0.3F * on;
                bodyX -= on * 0.25F;
            }
            case MuscleBoss.LEAP -> {
                float crouch = env(t, 0, 10, 13, 15), air = seg(t, 14, 20);
                bodyY -= crouch * 3.0F;
                bodyX -= crouch * 0.4F;
                armR = lerp(armR, 2.9F, air);
                armL = lerp(armL, 2.9F, air);
                foreR = lerp(foreR, 0.4F, air);
                foreL = lerp(foreL, 0.4F, air);
            }
            case MuscleBoss.CLAP -> {
                float open = env(t, 0, 18, 19, 22), shut = env(t, 20, 23, 30, 40);
                armR = lerp(armR, 1.45F, Math.max(open, shut));
                armL = lerp(armL, 1.45F, Math.max(open, shut));
                foreR = lerp(foreR, 0.1F, Math.max(open, shut));
                foreL = lerp(foreL, 0.1F, Math.max(open, shut));
                spread += open * 1.2F;
                reach = shut * 0.35F;
                bodyX += open * 0.2F - shut * 0.2F;
            }
            default -> {
            }
        }
        pos(bone("body"), 0, bodyY, 0);
        rot(bone("body"), bodyX, bodyYaw, shake);
        rot(bone("head"), headX - bodyX * 0.7F, headY - bodyYaw * 0.8F, shake * 2.0F);
        // loaded model: the mob's right arm is at +X, a positive Y rotation turns what points forward inward
        rot(bone("arm_r"), armR, reach, spread);
        rot(bone("arm_l"), armL, -reach, -spread);
        rot(bone("forearm_r"), foreR, in, 0);
        rot(bone("forearm_l"), foreL, -in, 0);
        rot(bone("leg_r"), -gait * 0.9F, 0, 0);
        rot(bone("leg_l"), gait * 0.9F, 0, 0);
        CoreGeoBone sweat = bone("sweat");
        if (sweat != null) sweat.setHidden(!shy);
        pos(sweat, 0, -((age * 0.12F) % 2.0F), 0);
    }
}
