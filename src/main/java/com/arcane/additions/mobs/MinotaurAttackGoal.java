package com.arcane.additions.mobs;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;

import java.util.EnumSet;

/** Chooses the next attack of the Labyrinth Minotaur while it is idle, and chases the target. */
public class MinotaurAttackGoal extends Goal {
    private final LabyrinthMinotaur boss;
    private int repath;

    public MinotaurAttackGoal(LabyrinthMinotaur boss) {
        this.boss = boss;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        LivingEntity t = boss.getTarget();
        return t != null && t.isAlive();
    }

    @Override
    public boolean canContinueToUse() {
        return canUse() || boss.getState() != LabyrinthMinotaur.IDLE;
    }

    @Override
    public void start() {
        boss.setAggressive(true);
        repath = 0;
    }

    @Override
    public void stop() {
        boss.setAggressive(false);
        boss.getNavigation().stop();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (boss.getState() != LabyrinthMinotaur.IDLE) return; // the boss runs its own attacks
        LivingEntity target = boss.getTarget();
        if (target == null) return;
        boss.getLookControl().setLookAt(target, 30.0F, 30.0F);
        double dist = boss.distanceTo(target);

        if (!boss.isEnraged() && boss.getHealth() < boss.getMaxHealth() * 0.5F) {
            boss.startState(LabyrinthMinotaur.ROAR);
            return;
        }
        if (boss.chargeCooldown <= 0 && dist >= 7.0 && dist <= 26.0 && boss.getSensing().hasLineOfSight(target)) {
            boss.startState(LabyrinthMinotaur.CHARGE_WINDUP);
            return;
        }
        boolean canSlam = dist < 4.8 && boss.slamCooldown <= 0;
        boolean canSweep = dist < 6.0 && boss.sweepCooldown <= 0;
        if (canSlam && canSweep) {
            boss.startState(boss.getRandom().nextBoolean() ? LabyrinthMinotaur.SLAM : LabyrinthMinotaur.SWEEP);
            return;
        }
        if (canSweep) {
            boss.startState(LabyrinthMinotaur.SWEEP);
            return;
        }
        if (canSlam) {
            boss.startState(LabyrinthMinotaur.SLAM);
            return;
        }
        if (--repath <= 0) {
            repath = 6;
            boss.getNavigation().moveTo(target, 1.0);
        }
    }
}
