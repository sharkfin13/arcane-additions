package com.arcane.additions.mobs.client;

import com.arcane.additions.ArcaneAdditions;
import com.arcane.additions.mobs.FenrirCub;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;

import static com.arcane.additions.mobs.client.Bones.lerp;
import static com.arcane.additions.mobs.client.Bones.pos;
import static com.arcane.additions.mobs.client.Bones.rot;

/**
 * All motion of the Fenrir Cub is computed here: a trot that turns into a bounding gallop as it speeds up,
 * body and spine movement, head look, panting, ear flicks, a wagging tail with a lagging tip, a bite lunge, a
 * sitting pose and a death in which it drops flat on its belly with all four legs spread out.
 * Sign convention as in MinotaurModel (positive X swings a hanging limb forward).
 */
public class FenrirModel extends GeoModel<FenrirCub> {
    private static final ResourceLocation MODEL = new ResourceLocation(ArcaneAdditions.MODID, "geo/fenrir_cub.geo.json");
    private static final ResourceLocation TEXTURE = new ResourceLocation(ArcaneAdditions.MODID, "textures/entity/fenrir_cub.png");
    private static final ResourceLocation ANIMATION = new ResourceLocation(ArcaneAdditions.MODID, "animations/fenrir_cub.animation.json");

    @Override
    public ResourceLocation getModelResource(FenrirCub animatable) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(FenrirCub animatable) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(FenrirCub animatable) {
        return ANIMATION;
    }

    @Override
    public void setCustomAnimations(FenrirCub e, long instanceId, AnimationState<FenrirCub> animationState) {
        super.setCustomAnimations(e, instanceId, animationState);

        CoreGeoBone body = this.getAnimationProcessor().getBone("body");
        CoreGeoBone head = this.getAnimationProcessor().getBone("head");
        CoreGeoBone jaw = this.getAnimationProcessor().getBone("jaw");
        CoreGeoBone earL = this.getAnimationProcessor().getBone("ear_l");
        CoreGeoBone earR = this.getAnimationProcessor().getBone("ear_r");
        CoreGeoBone tail = this.getAnimationProcessor().getBone("tail");
        CoreGeoBone tailTip = this.getAnimationProcessor().getBone("tail_tip");
        CoreGeoBone fl = this.getAnimationProcessor().getBone("leg_fl");
        CoreGeoBone fr = this.getAnimationProcessor().getBone("leg_fr");
        CoreGeoBone bl = this.getAnimationProcessor().getBone("leg_bl");
        CoreGeoBone br = this.getAnimationProcessor().getBone("leg_br");

        float pt = animationState.getPartialTick();
        float t = e.tickCount + pt;
        boolean alive = e.isAlive() && e.deathTime == 0;
        float s = alive ? Math.min(1.0F, e.walkAnimation.speed(pt)) : 0.0F;
        float ph = e.walkAnimation.position(pt) * 0.9F;
        float run = Mth.clamp((s - 0.45F) * 2.5F, 0.0F, 1.0F);
        float sit = e.sitBlend(pt);
        float move = 1.0F - sit;
        boolean happy = e.isTame() && e.getOwner() != null && e.distanceToSqr(e.getOwner()) < 144.0;

        // ---- legs: diagonal trot -> bounding gallop ----
        float swing = (0.9F + 0.45F * run) * s * move;
        float pFl = 0.0F;
        float pFr = Mth.PI * (1.0F - 0.85F * run);
        float pBr = 0.6F * Mth.PI * run;
        float pBl = Mth.PI * (1.0F - run) + 0.75F * Mth.PI * run;
        float flx = Mth.cos(ph + pFl) * swing;
        float frx = Mth.cos(ph + pFr) * swing;
        float brx = Mth.cos(ph + pBr) * swing * 1.1F;
        float blx = Mth.cos(ph + pBl) * swing * 1.1F;
        float flz = 0.0F;
        float frz = 0.0F;
        float legY = 0.0F;

        // ---- body: bounce, spine rock, breathing ----
        float bodyY = Math.abs(Mth.cos(ph)) * 0.55F * s * (1.0F + run) * move;
        float bodyX = Mth.sin(ph + 0.6F) * 0.09F * run * move;
        float bodyZ = Mth.sin(ph) * 0.03F * s * (1.0F - run) * move;
        float breathe = Mth.sin(t * 0.13F);
        float bodyScale = 1.0F + breathe * 0.012F;

        // ---- sit: haunches drop, front stays up, hind legs fold forward and out ----
        bodyX += 0.45F * sit;
        bodyY -= 2.6F * sit;
        float sitBlx = 1.0F * sit;
        float sitBrx = 1.0F * sit;
        blx = blx * move + sitBlx;
        brx = brx * move + sitBrx;
        float blz = -0.4F * sit;
        float brz = 0.4F * sit;
        float hindY = -3.3F * sit;

        // ---- head: look, bob, tilt, bite ----
        float pitch = -Mth.lerp(pt, e.xRotO, e.getXRot()) * Mth.DEG_TO_RAD;
        float yaw = Mth.wrapDegrees(-Mth.rotLerp(pt, e.yHeadRotO, e.yHeadRot) + Mth.rotLerp(pt, e.yBodyRotO, e.yBodyRot)) * Mth.DEG_TO_RAD;
        yaw = Mth.clamp(yaw, -1.0F, 1.0F);
        float headX = pitch - bodyX * 0.8F;
        headX += -Mth.sin(ph + 0.6F) * 0.06F * run;
        float headZ = Mth.sin(t * 0.05F + e.getId()) * 0.06F * (1.0F - s);
        if (e.isTame() && happy && s < 0.1F) headZ += 0.12F; // curious head tilt
        float bite = Mth.sin(e.getAttackAnim(pt) * Mth.PI);
        headX -= 0.4F * bite;
        float jawX = -0.55F * bite;
        if (s > 0.7F || (sit > 0.5F && happy)) {
            jawX += -0.1F - Mth.sin(t * 0.55F) * 0.07F; // panting
        }

        // ---- tail: wag with a lagging tip ----
        float tailX = e.isTame() ? (happy ? -0.45F : 0.15F) : 0.35F;
        tailX = lerp(tailX, -0.1F, run);
        tailX = lerp(tailX, 0.7F, sit);
        float wagSpeed = happy ? 0.62F : 0.18F;
        float wagAmp = happy ? 0.55F : 0.12F;
        float wag = Mth.sin(t * wagSpeed);
        float tailY = wag * wagAmp * (1.0F - run * 0.7F);
        float tipY = Mth.sin(t * wagSpeed - 1.1F) * wagAmp * 0.8F;

        // ---- ears: flick now and then, flatten when running ----
        float flick = (float) Math.pow(Math.max(0.0F, Mth.sin(t * 0.13F + e.getId() * 1.7F)), 14.0) * 0.5F;
        float earBack = 0.6F * run;
        float earZ = 0.12F + flick;

        if (!alive) {
            jawX = -0.3F;
            tailX = 0.8F;
        }

        // ---- death: it drops onto its belly with all four legs thrown out to the sides (a little overshoot) ----
        if (!alive && e.deathTime > 0) {
            float q = Mth.clamp((e.deathTime + pt) / 10.0F, 0.0F, 1.0F) - 1.0F;
            float d = 1.0F + 2.4F * q * q * q + 1.4F * q * q;
            flx = -0.5F * d;
            frx = -0.5F * d;
            blx = 0.55F * d;
            brx = 0.55F * d;
            flz = -1.2F * d;
            frz = 1.2F * d;
            blz = -1.15F * d;
            brz = 1.15F * d;
            bodyY = -4.4F * d;
            bodyX = 0.0F;
            bodyZ = 0.0F;
            legY = -4.4F * d;
            hindY = legY;
            headX = -0.25F * d;
            earZ = 0.5F * d;
            flick = 0.0F;
        }

        rot(fl, flx, 0.0F, flz);
        rot(fr, frx, 0.0F, frz);
        rot(bl, blx, 0.0F, blz);
        rot(br, brx, 0.0F, brz);
        pos(fl, 0.0F, legY, 0.0F);
        pos(fr, 0.0F, legY, 0.0F);
        pos(bl, 0.0F, hindY, 0.0F);
        pos(br, 0.0F, hindY, 0.0F);
        pos(body, 0.0F, bodyY, 0.0F);
        rot(body, bodyX, 0.0F, bodyZ);
        body.setScaleY(bodyScale);
        rot(head, headX, yaw, headZ);
        rot(jaw, jawX, 0.0F, 0.0F);
        rot(earL, earBack, 0.0F, earZ);
        rot(earR, earBack, 0.0F, -earZ - flick * 0.4F);
        rot(tail, tailX, tailY, 0.0F);
        rot(tailTip, tailX * 0.5F + Mth.sin(t * wagSpeed - 0.6F) * 0.1F * wagAmp, tipY, 0.0F);
    }
}
