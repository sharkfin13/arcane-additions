package com.arcane.additions.anime;

/**
 * The shapes a transformed player takes, built from turned boxes. Sizes are those of a normal player (1.8 tall, feet at
 * 0, +z forward); the size of a big form comes from scaling the player. No game classes here.
 */
public final class MorphModels {
    private MorphModels() {}

    /** A turn and a move applied to points: a small stack-free matrix. */
    private static final class M {
        final float[] m;

        M() {
            m = new float[]{1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0};
        }

        private M(float[] v) {
            m = v;
        }

        private M mul(float[] b) {
            float[] r = new float[12];
            for (int row = 0; row < 3; row++) {
                for (int col = 0; col < 4; col++) {
                    r[row * 4 + col] = m[row * 4] * b[col] + m[row * 4 + 1] * b[4 + col] + m[row * 4 + 2] * b[8 + col] + (col == 3 ? m[row * 4 + 3] : 0);
                }
            }
            return new M(r);
        }

        M at(float x, float y, float z) {
            return mul(new float[]{1, 0, 0, x, 0, 1, 0, y, 0, 0, 1, z});
        }

        /** Nose down for positive angles. */
        M pitch(float a) {
            return mul(new float[]{1, 0, 0, 0, 0, cos(a), -sin(a), 0, 0, sin(a), cos(a), 0});
        }

        M yaw(float a) {
            return mul(new float[]{cos(a), 0, sin(a), 0, 0, 1, 0, 0, -sin(a), 0, cos(a), 0});
        }

        M roll(float a) {
            return mul(new float[]{cos(a), -sin(a), 0, 0, sin(a), cos(a), 0, 0, 0, 0, 1, 0});
        }

        void put(float[] out, int at, float x, float y, float z) {
            for (int r = 0; r < 3; r++) out[at + r] = m[r * 4] * x + m[r * 4 + 1] * y + m[r * 4 + 2] * z + m[r * 4 + 3];
        }
    }

    private static float sin(float a) {
        return (float) Math.sin(a);
    }

    private static float cos(float a) {
        return (float) Math.cos(a);
    }

    private static void quad(FxImpact.Pen p, M m, int c, float... v) {
        float[] out = new float[12];
        for (int i = 0; i < 4; i++) m.put(out, i * 3, v[i * 3], v[i * 3 + 1], v[i * 3 + 2]);
        p.face(out, c);
    }

    /** A box whose front end (+z) can be thinner than its back: w/h are half sizes. Faces are wound to look outward. */
    private static void taper(FxImpact.Pen p, M m, float z0, float w0, float h0, float z1, float w1, float h1, int c, int under) {
        quad(p, m, c, -w0, h0, z0, -w1, h1, z1, w1, h1, z1, w0, h0, z0); // top
        quad(p, m, under, -w0, -h0, z0, w0, -h0, z0, w1, -h1, z1, -w1, -h1, z1); // bottom
        quad(p, m, c, w0, -h0, z0, w0, h0, z0, w1, h1, z1, w1, -h1, z1);
        quad(p, m, c, -w0, -h0, z0, -w1, -h1, z1, -w1, h1, z1, -w0, h0, z0);
        quad(p, m, c, -w1, -h1, z1, w1, -h1, z1, w1, h1, z1, -w1, h1, z1); // front
        quad(p, m, c, -w0, -h0, z0, -w0, h0, z0, w0, h0, z0, w0, -h0, z0); // back
    }

    private static void box(FxImpact.Pen p, M m, float x, float y, float z, float w, float h, float d, int c) {
        taper(p, m.at(x, y, z), -d, w, h, d, w, h, c, c);
    }

    /** A limb hanging down from a joint. */
    private static void limb(FxImpact.Pen p, M m, float w, float len, float d, int c) {
        box(p, m, 0, -len / 2, 0, w, len / 2, d, c);
    }

    /**
     * swing/amount: the walk cycle. age: ticks. headYaw/headPitch: radians, relative to the body. attack: 0 to 1 through
     * a swing of the arm. air: off the ground (wings beat hard, legs hang).
     */
    public static void draw(FxImpact.Pen p, String kind, float swing, float amount, float age, float headYaw, float headPitch, float attack, boolean air) {
        M root = new M();
        switch (kind) {
            case "dragon" -> dragon(p, root, swing, amount, age, headYaw, headPitch, attack, air);
            case "cow" -> cow(p, root, swing, amount, age, headYaw, headPitch, attack);
            case "eel" -> eel(p, root, swing, amount, age, headYaw, headPitch, attack);
            case "ape" -> ape(p, root, swing, amount, age, headYaw, headPitch, attack);
            default -> { }
        }
    }

    // ---- Ryukyu's dragon: pale grey scales, black horns, yellow eyes, her blonde hair ----

    private static void dragon(FxImpact.Pen p, M root, float swing, float amount, float age, float headYaw, float headPitch, float attack, boolean air) {
        int scale = 0xB4BAB4, dark = 0x969E98, belly = 0xDCDCCC, horn = 0x1E1E24, claw = 0x2C2C32, skin = 0x8A948E;
        float breathe = sin(age * 0.09F) * 0.015F;
        M body = root.at(0, 0.92F + breathe + (air ? sin(age * 0.35F) * 0.05F : 0), 0).pitch(-0.1F);
        taper(p, body, -0.55F, 0.24F, 0.23F, 0.05F, 0.33F, 0.32F, scale, belly);
        taper(p, body, 0.05F, 0.33F, 0.32F, 0.5F, 0.27F, 0.3F, scale, belly);
        for (int i = 0; i < 6; i++) { // ridge along the back
            float z = -0.45F + i * 0.17F;
            taper(p, body.at(0, 0.28F + (i > 1 && i < 5 ? 0.06F : 0), z).pitch(-1.1F), 0, 0.03F, 0.05F, 0.14F, 0.004F, 0.008F, horn, horn);
        }
        // neck and head
        M n1 = body.at(0, 0.12F, 0.44F).pitch(-0.75F);
        taper(p, n1, -0.05F, 0.19F, 0.2F, 0.38F, 0.14F, 0.15F, scale, belly);
        M n2 = n1.at(0, 0, 0.34F).pitch(-0.3F);
        taper(p, n2, -0.03F, 0.14F, 0.15F, 0.34F, 0.11F, 0.12F, scale, belly);
        M head = n2.at(0, 0, 0.32F).pitch(1.0F + headPitch * 0.7F).yaw(headYaw * 0.7F);
        taper(p, head, -0.08F, 0.16F, 0.14F, 0.2F, 0.15F, 0.12F, scale, scale);
        float open = 0.08F + sin(Math.min(1, attack) * 3.14159F) * 0.55F;
        taper(p, head.at(0, 0.015F, 0.2F), 0, 0.12F, 0.075F, 0.34F, 0.07F, 0.045F, scale, dark); // snout
        M jaw = head.at(0, -0.08F, 0.12F).pitch(open);
        taper(p, jaw, 0, 0.11F, 0.035F, 0.38F, 0.055F, 0.022F, dark, belly);
        for (int side = -1; side <= 1; side += 2) {
            box(p, head, side * 0.152F, 0.04F, 0.11F, 0.008F, 0.035F, 0.05F, 0xFFD028);
            box(p, head, side * 0.162F, 0.04F, 0.115F, 0.003F, 0.032F, 0.01F, horn);
            box(p, head, side * 0.14F, 0.095F, 0.11F, 0.035F, 0.02F, 0.08F, dark); // brow
            box(p, head, side * 0.045F, 0.075F, 0.52F, 0.014F, 0.012F, 0.015F, horn); // nostril
            M h = head.at(side * 0.09F, 0.11F, -0.03F).yaw(3.14159F - side * 0.28F).pitch(-0.45F);
            taper(p, h, 0, 0.045F, 0.045F, 0.24F, 0.028F, 0.028F, horn, horn);
            taper(p, h.at(0, 0, 0.23F).pitch(-0.45F), 0, 0.028F, 0.028F, 0.2F, 0.004F, 0.004F, horn, horn);
            for (int t = 0; t < 4; t++) { // fangs
                box(p, head, side * (0.095F - t * 0.008F), -0.07F, 0.24F + t * 0.075F, 0.01F, 0.025F, 0.01F, 0xF4F0E4);
                box(p, jaw, side * (0.075F - t * 0.008F), 0.045F, 0.12F + t * 0.075F, 0.009F, 0.018F, 0.009F, 0xF4F0E4);
            }
        }
        // her hair: a blonde crest, falling over the right eye
        taper(p, head.at(0, 0.15F, 0.05F).pitch(-0.2F), -0.3F, 0.05F, 0.02F, 0.14F, 0.13F, 0.035F, 0xE8C45C, 0xC8A444);
        taper(p, head.at(-0.12F, 0.13F, 0.16F).pitch(0.45F).yaw(-0.2F), 0, 0.05F, 0.018F, 0.2F, 0.012F, 0.008F, 0xF0D070, 0xC8A444);
        // wings: an arm, three fingers and the skin between them
        float beat = air ? sin(age * 0.55F) * 0.75F : sin(age * 0.07F) * 0.08F;
        for (int side = -1; side <= 1; side += 2) {
            M w = body.at(side * 0.24F, 0.24F, 0.22F).roll(side * (0.35F + beat));
            M arm = w.yaw(side * -0.15F);
            float ex = side * 0.75F, ey = 0.22F, ez = 0.12F;
            quad(p, arm, scale, 0, 0.04F, 0.05F, ex, ey + 0.035F, ez, ex, ey - 0.035F, ez, 0, -0.06F, 0.05F);
            float fold = air ? 0 : 0.35F;
            float[][] tips = {{side * (1.75F - fold), 0.3F - fold * 0.3F, -0.05F}, {side * (1.45F - fold), -0.12F, -0.62F}, {side * (0.9F - fold * 0.5F), -0.2F, -0.82F}};
            float[] prev = tips[0];
            for (int i = 0; i < 3; i++) {
                float[] t = tips[i];
                quad(p, arm, horn, ex, ey + 0.02F, ez, t[0], t[1] + 0.012F, t[2], t[0], t[1] - 0.012F, t[2], ex, ey - 0.02F, ez);
                if (i > 0) { // skin between two fingers, scalloped
                    float mx = (prev[0] + t[0]) * 0.44F + ex * 0.12F, my = (prev[1] + t[1]) * 0.44F + ey * 0.12F, mz = (prev[2] + t[2]) * 0.44F + ez * 0.12F;
                    quad(p, arm, skin, ex, ey, ez, prev[0], prev[1], prev[2], mx, my, mz, t[0], t[1], t[2]);
                }
                prev = t;
            }
            quad(p, arm, skin, 0, 0, 0.05F, ex, ey, ez, prev[0], prev[1], prev[2], side * 0.05F, -0.05F, -0.45F);
            taper(p, arm.at(ex, ey, ez), 0, 0.03F, 0.03F, 0.14F, 0.004F, 0.004F, claw, claw); // thumb claw
        }
        // tail
        M t = body.at(0, -0.02F, -0.52F);
        for (int i = 0; i < 7; i++) {
            float w0 = 0.2F - i * 0.026F, w1 = 0.2F - (i + 1) * 0.026F;
            t = t.yaw(sin(age * 0.11F + swing * 0.6F - i * 0.7F) * 0.13F).pitch(i < 3 ? -0.16F : 0.12F);
            taper(p, t, -0.25F, w1, w1, 0.01F, w0, w0, scale, belly);
            if (i < 5) taper(p, t.at(0, w0 * 0.8F, -0.1F).pitch(-2.0F), 0, 0.02F, 0.03F, 0.1F, 0.003F, 0.005F, horn, horn);
            t = t.at(0, 0, -0.24F);
        }
        // legs: hind legs bent like a beast's, fore legs with hands
        for (int side = -1; side <= 1; side += 2) {
            float step = air ? 0 : sin(swing * 0.66F + (side > 0 ? 0 : 3.14159F)) * amount * 0.8F;
            M hip = body.at(side * 0.27F, -0.05F, -0.32F).pitch((air ? 0.5F : -0.55F) + step);
            limb(p, hip, 0.12F, 0.46F, 0.15F, scale);
            M shin = hip.at(0, -0.42F, 0).pitch(1.0F);
            limb(p, shin, 0.085F, 0.34F, 0.09F, dark);
            foot(p, shin.at(0, -0.33F, 0).pitch(-0.35F - step), scale, claw);
            M sh = body.at(side * 0.28F, -0.02F, 0.34F).pitch((air ? -0.8F : -0.15F) - step * 0.8F - sin(attack * 3.14159F) * (side > 0 ? 1.4F : 0));
            limb(p, sh, 0.1F, 0.4F, 0.11F, scale);
            M fore = sh.at(0, -0.37F, 0).pitch(-0.25F);
            limb(p, fore, 0.075F, 0.37F, 0.08F, dark);
            foot(p, fore.at(0, -0.36F, 0).pitch(0.4F + step * 0.8F), scale, claw);
        }
    }

    private static void foot(FxImpact.Pen p, M m, int c, int claw) {
        box(p, m, 0, -0.02F, 0.07F, 0.1F, 0.045F, 0.11F, c);
        for (int i = -1; i <= 1; i++) taper(p, m.at(i * 0.065F, -0.035F, 0.17F).pitch(0.3F), 0, 0.022F, 0.022F, 0.13F, 0.003F, 0.003F, claw, claw);
    }

    // ---- a cow: white with black patches --------------------------------

    private static void cow(FxImpact.Pen p, M root, float swing, float amount, float age, float headYaw, float headPitch, float attack) {
        int white = 0xEEEAE2, black = 0x26242A, pink = 0xE8A0A0, hoof = 0x3A302C;
        M body = root.at(0, 0.98F + Math.abs(sin(swing * 0.66F)) * amount * 0.04F, -0.08F);
        box(p, body, 0, 0, 0, 0.36F, 0.34F, 0.62F, white);
        box(p, body, 0.365F, 0.08F, 0.18F, 0.004F, 0.2F, 0.22F, black);
        box(p, body, -0.365F, -0.04F, -0.24F, 0.004F, 0.22F, 0.24F, black);
        box(p, body, 0.08F, 0.345F, -0.22F, 0.22F, 0.004F, 0.2F, black);
        box(p, body, 0, -0.36F, -0.28F, 0.16F, 0.05F, 0.15F, pink); // udder
        M head = body.at(0, 0.2F, 0.64F).pitch(headPitch * 0.6F + sin(attack * 3.14159F) * 0.7F).yaw(headYaw * 0.6F);
        box(p, head, 0, 0.04F, 0.18F, 0.22F, 0.22F, 0.18F, white);
        box(p, head, 0.12F, 0.12F, 0.365F, 0.09F, 0.11F, 0.004F, black);
        box(p, head, 0, -0.09F, 0.4F, 0.17F, 0.1F, 0.06F, pink); // muzzle
        for (int side = -1; side <= 1; side += 2) {
            box(p, head, side * 0.07F, -0.08F, 0.463F, 0.022F, 0.022F, 0.004F, black);
            box(p, head, side * 0.12F, 0.09F, 0.375F, 0.028F, 0.028F, 0.004F, black);
            box(p, head, side * 0.29F, 0.12F, 0.1F, 0.09F, 0.045F, 0.04F, black); // ears
            taper(p, head.at(side * 0.16F, 0.24F, 0.14F).yaw(side * 1.2F).pitch(-0.7F), 0, 0.045F, 0.045F, 0.2F, 0.008F, 0.008F, 0xD8CCA8, 0xB8AC88);
        }
        for (int i = 0; i < 4; i++) {
            float x = i % 2 == 0 ? -0.24F : 0.24F, z = i < 2 ? 0.42F : -0.48F;
            float step = sin(swing * 0.66F + (i == 0 || i == 3 ? 0 : 3.14159F)) * amount;
            M leg = body.at(x, -0.28F, z).pitch(step);
            limb(p, leg, 0.11F, 0.58F, 0.12F, white);
            box(p, leg, 0, -0.64F, 0.005F, 0.115F, 0.06F, 0.125F, hoof);
        }
        M tail = body.at(0, 0.24F, -0.63F).pitch(0.25F).roll(sin(age * 0.13F) * 0.35F);
        limb(p, tail, 0.03F, 0.6F, 0.03F, white);
        box(p, tail, 0, -0.66F, 0, 0.05F, 0.09F, 0.05F, black);
    }

    // ---- an eel: one long body in a wave --------------------------------

    private static void eel(FxImpact.Pen p, M root, float swing, float amount, float age, float headYaw, float headPitch, float attack) {
        int back = 0x36423A, belly = 0xCCC498, fin = 0x24302C;
        float phase = age * (0.22F + amount * 0.3F) + swing * 0.3F;
        M m = root.at(sin(phase) * 0.06F, 0.3F, 0.75F).yaw(headYaw * 0.4F).pitch(headPitch * 0.4F);
        float open = 0.05F + sin(Math.min(1, attack) * 3.14159F) * 0.5F;
        taper(p, m, 0, 0.17F, 0.15F, 0.34F, 0.1F, 0.07F, back, back);
        taper(p, m.at(0, -0.1F, 0).pitch(open), 0, 0.14F, 0.045F, 0.34F, 0.08F, 0.025F, belly, belly);
        for (int side = -1; side <= 1; side += 2) {
            box(p, m, side * 0.14F, 0.06F, 0.16F, 0.012F, 0.04F, 0.04F, 0xF0E070);
            box(p, m, side * 0.154F, 0.06F, 0.17F, 0.004F, 0.018F, 0.018F, 0x101010);
            M f = m.at(side * 0.16F, -0.07F, -0.12F).roll(side * (0.4F + sin(age * 0.3F) * 0.25F));
            quad(p, f, fin, 0, 0, 0.06F, side * 0.2F, 0, -0.02F, side * 0.16F, 0, -0.16F, 0, 0, -0.08F);
        }
        M t = m;
        float len = 0.24F;
        for (int i = 0; i < 14; i++) {
            float w0 = 0.17F * (1 - i / 18F), w1 = 0.17F * (1 - (i + 1) / 18F);
            t = t.yaw(cos(phase - i * 0.55F) * (0.1F + i * 0.012F) - cos(phase - (i - 1) * 0.55F) * (i == 0 ? 0 : 0.1F + (i - 1) * 0.012F))
                    .pitch(i < 2 ? -headPitch * 0.2F : 0);
            taper(p, t, -len - 0.01F, w1, w1 * 0.92F, 0.01F, w0, w0 * 0.92F, back, belly);
            quad(p, t, fin, 0, w0 * 0.8F, 0, 0, w0 * 0.92F + 0.09F, -0.06F, 0, w1 * 0.92F + 0.09F, -len - 0.04F, 0, w1 * 0.8F, -len);
            t = t.at(0, 0, -len);
        }
        quad(p, t, fin, 0, 0.04F, 0, 0, 0.16F, -0.3F, 0, -0.12F, -0.24F, 0, -0.04F, 0);
    }

    // ---- a great ape: long arms, knuckles down --------------------------

    private static void ape(FxImpact.Pen p, M root, float swing, float amount, float age, float headYaw, float headPitch, float attack) {
        int fur = 0x4C3628, deep = 0x38261C, skin = 0x9A7460;
        float bob = sin(age * 0.09F) * 0.012F + Math.abs(sin(swing * 0.66F)) * amount * 0.05F;
        M hips = root.at(0, 0.68F + bob, -0.12F);
        box(p, hips, 0, 0, 0, 0.25F, 0.16F, 0.2F, deep);
        M chest = hips.at(0, 0.1F, 0).pitch(0.45F);
        taper(p, chest.at(0, 0.3F, 0).pitch(-1.5708F), -0.3F, 0.27F, 0.2F, 0.32F, 0.46F, 0.29F, fur, fur);
        box(p, chest, 0, 0.42F, 0.29F, 0.24F, 0.14F, 0.012F, skin);
        M head = chest.at(0, 0.66F, 0.16F).pitch(-0.4F + headPitch * 0.7F).yaw(headYaw * 0.8F);
        box(p, head, 0, 0.1F, 0.02F, 0.2F, 0.19F, 0.19F, fur);
        box(p, head, 0, 0.07F, 0.215F, 0.14F, 0.12F, 0.008F, skin);
        box(p, head, 0, 0.17F, 0.23F, 0.18F, 0.035F, 0.03F, deep); // brow
        float open = sin(Math.min(1, attack) * 3.14159F) * 0.08F;
        box(p, head, 0, -0.02F - open, 0.25F, 0.12F, 0.06F, 0.06F, skin);
        for (int side = -1; side <= 1; side += 2) {
            box(p, head, side * 0.065F, 0.12F, 0.226F, 0.024F, 0.018F, 0.004F, 0x14100C);
            box(p, head, side * 0.03F, 0.025F, 0.315F, 0.012F, 0.012F, 0.004F, 0x14100C);
            box(p, head, side * 0.22F, 0.1F, 0, 0.025F, 0.07F, 0.05F, skin);
            float step = sin(swing * 0.66F + (side > 0 ? 0 : 3.14159F)) * amount;
            float hit = sin(Math.min(1, attack) * 3.14159F) * (side > 0 ? 1.9F : 0.4F);
            M arm = chest.at(side * 0.55F, 0.52F, 0.02F).pitch(-0.45F - step * 0.8F - hit).roll(side * 0.1F);
            limb(p, arm, 0.14F, 0.55F, 0.15F, fur);
            M fore = arm.at(0, -0.52F, 0).pitch(-0.12F);
            limb(p, fore, 0.16F, 0.5F, 0.17F, deep);
            box(p, fore, 0, -0.56F, 0.03F, 0.15F, 0.11F, 0.17F, skin);
            M leg = hips.at(side * 0.2F, -0.05F, 0).pitch(-0.35F + step);
            limb(p, leg, 0.14F, 0.34F, 0.16F, fur);
            M shin = leg.at(0, -0.31F, 0).pitch(0.6F);
            limb(p, shin, 0.11F, 0.32F, 0.12F, deep);
            box(p, shin.at(0, -0.32F, 0).pitch(-0.25F - step), 0, -0.02F, 0.08F, 0.13F, 0.055F, 0.17F, skin);
        }
    }
}
