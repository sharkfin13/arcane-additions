package com.arcane.additions.mobs.client;

import software.bernie.geckolib.core.animatable.model.CoreGeoBone;

/** Small helpers for moving bones from code. Rotations are in radians; positions are in model pixels. */
final class Bones {
    private Bones() {
    }

    static void rot(CoreGeoBone b, float x, float y, float z) {
        if (b == null) return;
        b.setRotX(x);
        b.setRotY(y);
        b.setRotZ(z);
    }

    static void pos(CoreGeoBone b, float x, float y, float z) {
        if (b == null) return;
        b.setPosX(x);
        b.setPosY(y);
        b.setPosZ(z);
    }

    static float smooth(float k) {
        k = Math.max(0.0F, Math.min(1.0F, k));
        return k * k * (3.0F - 2.0F * k);
    }

    static float lerp(float a, float b, float k) {
        return a + (b - a) * k;
    }
}
