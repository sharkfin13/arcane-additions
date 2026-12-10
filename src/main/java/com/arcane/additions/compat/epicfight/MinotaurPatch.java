package com.arcane.additions.compat.epicfight;

import com.arcane.additions.mobs.LabyrinthMinotaur;
import yesman.epicfight.api.animation.Animator;
import yesman.epicfight.api.animation.LivingMotions;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.api.asset.AssetAccessor;
import yesman.epicfight.world.capabilities.entitypatch.MobPatch;
import yesman.epicfight.world.damagesource.StunType;

/** Epic Fight patch of the Labyrinth Minotaur: animations only, the boss keeps its own AI. */
public class MinotaurPatch extends MobPatch<LabyrinthMinotaur> {
    @Override
    public void initAnimator(Animator animator) {
        super.initAnimator(animator);
        animator.addLivingAnimation(LivingMotions.IDLE, EfCommon.MINO_IDLE);
        animator.addLivingAnimation(LivingMotions.WALK, EfCommon.MINO_WALK);
        animator.addLivingAnimation(LivingMotions.CHASE, EfCommon.MINO_WALK);
        animator.addLivingAnimation(LivingMotions.DEATH, EfCommon.MINO_DEATH);
    }

    @Override
    public void updateMotion(boolean considerInaction) {
        if (this.original.getHealth() <= 0.0F) {
            this.currentLivingMotion = LivingMotions.DEATH;
        } else if (this.original.getState() != LabyrinthMinotaur.IDLE) {
            // an attack animation is playing: no walk or idle may cut into it (nothing is registered for INACTION)
            this.currentLivingMotion = LivingMotions.INACTION;
        } else {
            this.commonMobUpdateMotion(considerInaction);
        }
        this.currentCompositeMotion = this.currentLivingMotion;
    }

    @Override
    protected void initAI() {
        // keep the boss's own goals
    }

    @Override
    public boolean applyStun(StunType stunType, float stunTime) {
        return false; // a boss does not flinch
    }

    @Override
    public AssetAccessor<? extends StaticAnimation> getHitAnimation(StunType stunType) {
        return null;
    }
}
