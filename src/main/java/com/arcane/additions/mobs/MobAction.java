package com.arcane.additions.mobs;

/**
 * Timing of the attack motions of the Golem and the Sorceress, shared by the entities (which deal the damage on the
 * HIT tick) and the model (which animates by the same numbers). Every motion goes: wind-up until HIT - SNAP, a quick
 * snap to the strike pose (SNAP ticks), the strike pose is held for HOLD ticks (the impact), then the body eases back
 * to rest until END.
 */
public final class MobAction {
    private MobAction() {}

    public static final int SNAP = 2;
    public static final int HOLD = 3;

    // ---- Golem ----
    public static final int G_SLAM = 1;
    public static final int G_HOOK_R = 2;
    public static final int G_HOOK_L = 3;
    public static final int G_UPPER = 4;
    /** Jump attack: crouch until G_JUMP_LAUNCH, airborne until it lands (the tick then jumps to the HIT tick). */
    public static final int G_JUMP = 5;
    public static final int G_JUMP_LAUNCH = 10;

    // ---- Sorceress ----
    public static final int W_CAST_TWO = 1;
    public static final int W_CAST_ONE = 2;
    public static final int W_PALM = 3;
    /** The split: the illusions appear on the HIT tick. */
    public static final int W_SPLIT = 4;

    /** The tick of the hit (golem) or of the bolt leaving (sorceress). */
    public static int hit(boolean golem, int type) {
        if (golem) {
            return switch (type) {
                case G_SLAM -> 15;
                case G_UPPER -> 11;
                case G_JUMP -> 30;
                default -> 9;
            };
        }
        return switch (type) {
            case W_CAST_TWO -> 13;
            case W_CAST_ONE -> 9;
            case W_SPLIT -> 10;
            default -> 6;
        };
    }

    /** The tick at which the motion is over. */
    public static int end(boolean golem, int type) {
        if (golem) {
            return switch (type) {
                case G_SLAM -> 32;
                case G_UPPER -> 24;
                case G_JUMP -> 46;
                default -> 20;
            };
        }
        return switch (type) {
            case W_CAST_TWO -> 27;
            case W_CAST_ONE -> 20;
            case W_SPLIT -> 24;
            default -> 16;
        };
    }
}
