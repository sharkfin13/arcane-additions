package com.arcane.additions.compat.epicfight;

import com.arcane.additions.mobs.FenrirCub;
import yesman.epicfight.api.animation.Animator;
import yesman.epicfight.api.animation.LivingMotions;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.api.asset.AssetAccessor;
import yesman.epicfight.world.capabilities.entitypatch.MobPatch;
import yesman.epicfight.world.damagesource.StunType;

/** Epic Fight patch of the Fenrir Cub: animations only, the pet keeps its own goals. */
public class FenrirPatch extends MobPatch<FenrirCub> {
    @Override
    public void initAnimator(Animator animator) {
        super.initAnimator(animator);
        animator.addLivingAnimation(LivingMotions.IDLE, EfCommon.FEN_IDLE);
        animator.addLivingAnimation(LivingMotions.WALK, EfCommon.FEN_WALK);
        animator.addLivingAnimation(LivingMotions.RUN, EfCommon.FEN_RUN);
        animator.addLivingAnimation(LivingMotions.SIT, EfCommon.FEN_SIT);
        animator.addLivingAnimation(LivingMotions.DEATH, EfCommon.FEN_DEATH);
    }

    @Override
    public void updateMotion(boolean considerInaction) {
        if (this.original.getHealth() <= 0.0F) {
            this.currentLivingMotion = LivingMotions.DEATH;
        } else if (this.original.isInSittingPose()) {
            this.currentLivingMotion = LivingMotions.SIT;
        } else {
            this.commonMobUpdateMotion(considerInaction);
            if (this.currentLivingMotion == LivingMotions.WALK && this.original.walkAnimation.speed() > 0.55F) {
                this.currentLivingMotion = LivingMotions.RUN;
            }
        }
        this.currentCompositeMotion = this.currentLivingMotion;
    }

    @Override
    protected void initAI() {
        // keep the cub's own goals (following, sitting, biting)
    }

    @Override
    public boolean applyStun(StunType stunType, float stunTime) {
        return false;
    }

    @Override
    public AssetAccessor<? extends StaticAnimation> getHitAnimation(StunType stunType) {
        return null;
    }
}
