package com.arcane.additions.compat.epicfight;

import com.arcane.additions.mobs.BossMob;
import yesman.epicfight.api.animation.Animator;
import yesman.epicfight.api.animation.LivingMotions;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.api.asset.AssetAccessor;
import yesman.epicfight.world.capabilities.entitypatch.MobPatch;
import yesman.epicfight.world.damagesource.StunType;

/** Epic Fight patch of the three bosses: animations only, each boss keeps its own AI. */
public class BossPatch extends MobPatch<BossMob> {
    @Override
    public void initAnimator(Animator animator) {
        super.initAnimator(animator);
        EfCommon.BossAnims set = EfCommon.anims(this.original);
        animator.addLivingAnimation(LivingMotions.IDLE, set.idle);
        animator.addLivingAnimation(LivingMotions.WALK, set.walk);
        animator.addLivingAnimation(LivingMotions.CHASE, set.walk);
        animator.addLivingAnimation(LivingMotions.DEATH, set.death);
        if (set.angryIdle != null) {
            // two motions a mob never uses otherwise carry the stance of the man who stopped holding back
            animator.addLivingAnimation(LivingMotions.SIT, set.angryIdle);
            animator.addLivingAnimation(LivingMotions.KNEEL, set.angryWalk);
        }
    }

    @Override
    public void updateMotion(boolean considerInaction) {
        if (this.original.getHealth() <= 0.0F) {
            this.currentLivingMotion = LivingMotions.DEATH;
        } else if (this.original.getAction() != BossMob.IDLE) {
            // an attack animation is playing: no walk or idle may cut into it (nothing is registered for INACTION)
            this.currentLivingMotion = LivingMotions.INACTION;
        } else {
            this.commonMobUpdateMotion(considerInaction);
            if (this.original.isEnraged() && EfCommon.anims(this.original).angryIdle != null) {
                if (this.currentLivingMotion == LivingMotions.IDLE) this.currentLivingMotion = LivingMotions.SIT;
                else if (this.currentLivingMotion == LivingMotions.WALK || this.currentLivingMotion == LivingMotions.CHASE) {
                    this.currentLivingMotion = LivingMotions.KNEEL;
                }
            }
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
