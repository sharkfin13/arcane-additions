package com.arcane.additions.anime;

import java.util.Random;

/** What the Rasengan family does when it lands. Plain geometry with no game classes, so it can be previewed outside the game. */
final class FxImpact {
    private FxImpact() {}

    interface Pen {
        /** A solid four cornered face: x,y,z for each corner. */
        void face(float[] p, int color);

        /** Added light: tex is glow, swirl, ring or blades. flat lies on the ground, otherwise it faces the viewer. */
        void light(String tex, float y, float r, float spin, int color, float a, boolean flat);
    }

    private static final int WHITE = 0xFFFFFF, PALE = 0xC8F4FF, SKY = 0x38B0FF, DEEP = 0x1C5CE0, MINT = 0xC8FFE8, TEAL = 0x30C8B0;
    private static final float TAU = (float) (Math.PI * 2);

    private static float sin(float a) { return (float) Math.sin(a); }
    private static float cos(float a) { return (float) Math.cos(a); }
    private static float clamp(float v) { return Math.max(0F, Math.min(1F, v)); }
    private static float out(float t) { t = 1 - clamp(t); return 1 - t * t * t; }
    private static float rnd(Random r, float a) { return (r.nextFloat() - 0.5F) * 2 * a; }

    static boolean draw(Pen p, String kind, float age, float s, long seed) {
        Random r = new Random(seed);
        switch (kind) {
            case "rasenburst" -> burst(p, r, age, s);
            case "groundspiral" -> ground(p, r, age, s);
            case "shurikenstorm" -> storm(p, r, age, s, false);
            case "bijuustorm" -> storm(p, r, age, s, true);
            case "windshuriken", "bijuushuriken" -> disc(p, r, age, s, kind.startsWith("bijuu"));
            case "metalshuriken", "papershuriken", "boomerang", "puppetblades", "weaponrain" -> weapon(p, r, kind, age, s);
            default -> { return false; }
        }
        return true;
    }

    static void lights(Pen p, String kind, float age, float s) {
        switch (kind) {
            case "rasenburst" -> {
                float live = clamp(1 - (age - 14) / 10F);
                p.light("glow", 0, s * (1F + out(age / 5F) * 1.1F), 0, DEEP, 0.45F * live, false);
                if (age < 5) p.light("glow", 0, s * 2.8F, 0, PALE, 0.7F * (1 - age / 5F), false);
                p.light("swirl", 0, s * 2.4F * out(age / 6F), age * 61, SKY, 0.4F * live, false);
                p.light("ring", 0, s * 5F * out(age / 12F), 0, SKY, clamp(1 - age / 12F), true);
            }
            case "shurikenstorm", "bijuustorm" -> {
                int tint = kind.startsWith("bijuu") ? 0xB060C0 : 0x8CC8F0;
                if (age < 15) {
                    p.light("glow", 0, s * (0.5F + out(age / 8F)), 0, PALE, 0.7F * clamp((15 - age) / 6F), false);
                    p.light("swirl", 0, s * 1.5F * out(age / 10F), age * 47, tint, 0.45F * clamp((15 - age) / 6F), false);
                }
                // one bright flash as the dome is born
                if (age >= 9 && age < 17) p.light("glow", 0, s * 3.2F, 0, WHITE, 0.9F * (1 - (age - 9) / 8F), false);
                if (age >= 17) p.light("glow", s * 0.2F, s * 2.1F, 0, tint, 0.18F * clamp((72 - age) / 18F), false);
                if (age >= 9 && age < 26) p.light("ring", 0, s * 3.4F * out((age - 9) / 16F), 0, PALE, clamp(1 - (age - 9) / 16F), true);
            }
            case "windshuriken" -> {
                p.light("glow", 0, s * 1.5F, 0, SKY, 0.55F, false);
                p.light("blades", 0, s * 2.6F, age * 49, PALE, 0.35F, true);
            }
            case "bijuushuriken" -> {
                p.light("glow", 0, s * 1.7F, 0, 0x701858, 0.25F, false);
                p.light("blades", 0, s * 2.6F, age * 49, 0xE0C0F0, 0.3F, true);
            }
            default -> { }
        }
    }

    // ---- pieces -------------------------------------------------------------

    private static void quad(Pen p, int c, float... v) {
        p.face(v, c);
    }

    /** Turns a point about X then Y. */
    private static float[] turn(float x, float y, float z, float tilt, float yaw) {
        float y1 = y * cos(tilt) - z * sin(tilt), z1 = y * sin(tilt) + z * cos(tilt);
        return new float[]{x * cos(yaw) + z1 * sin(yaw), y1, -x * sin(yaw) + z1 * cos(yaw)};
    }

    /** A tapered band along part of a circle, lying in a tilted plane: wide in the middle, sharp at both ends. */
    private static void arc(Pen p, float R, float width, float start, float span, float tilt, float yaw, float lift, int c, float twist) {
        int n = Math.max(12, (int) (span * 7));
        for (int i = 0; i < n; i++) {
            float u0 = (float) i / n, u1 = (float) (i + 1) / n;
            float a0 = start + span * u0, a1 = start + span * u1;
            float w0 = width * sin(u0 * 3.14159F) * (0.4F + 0.6F * u0), w1 = width * sin(u1 * 3.14159F) * (0.4F + 0.6F * u1);
            float r0 = R * (1 + twist * u0), r1 = R * (1 + twist * u1);
            float[] a = turn(cos(a0) * (r0 - w0), 0, sin(a0) * (r0 - w0), tilt, yaw), b = turn(cos(a0) * (r0 + w0), 0, sin(a0) * (r0 + w0), tilt, yaw);
            float[] d = turn(cos(a1) * (r1 - w1), 0, sin(a1) * (r1 - w1), tilt, yaw), e = turn(cos(a1) * (r1 + w1), 0, sin(a1) * (r1 + w1), tilt, yaw);
            quad(p, c, a[0], a[1] + lift, a[2], b[0], b[1] + lift, b[2], e[0], e[1] + lift, e[2], d[0], d[1] + lift, d[2]);
        }
    }

    /** A thin diamond from a to b. */
    private static void needle(Pen p, float ax, float ay, float az, float bx, float by, float bz, float w, int c) {
        float dx = bx - ax, dy = by - ay, dz = bz - az;
        float sx = -dz, sz = dx, len = (float) Math.sqrt(sx * sx + sz * sz);
        if (len < 1e-4F) { sx = 1; sz = 0; len = 1; }
        sx *= w / len;
        sz *= w / len;
        float mx = ax + dx * 0.6F, my = ay + dy * 0.6F, mz = az + dz * 0.6F;
        quad(p, c, ax, ay, az, mx + sx, my, mz + sz, bx, by, bz, mx - sx, my, mz - sz);
        quad(p, c, ax, ay, az, mx, my + w, mz, bx, by, bz, mx, my - w, mz);
    }

    /** A round core made of bands crossing each other. */
    private static void orb(Pen p, float R, float age, int c) {
        for (int i = 0; i < 9; i++) arc(p, R * 0.55F, R * 0.5F, i + age * 0.9F, TAU * 0.8F, i * 0.7F, i * 2.1F + age * 0.3F, 0, c, 0);
    }

    private static void cube(Pen p, float x, float y, float z, float h, float tilt, float yaw, int c) {
        float[][] v = new float[8][];
        for (int i = 0; i < 8; i++) {
            float[] q = turn((i & 1) == 0 ? -h : h, (i & 2) == 0 ? -h : h, (i & 4) == 0 ? -h : h, tilt, yaw);
            v[i] = new float[]{q[0] + x, q[1] + y, q[2] + z};
        }
        int[][] f = {{0, 1, 3, 2}, {4, 5, 7, 6}, {0, 1, 5, 4}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 3, 7, 5}};
        float[] shade = {0.8F, 0.8F, 0.55F, 1.15F, 0.7F, 0.7F};
        for (int i = 0; i < 6; i++) {
            float[] a = v[f[i][0]], b = v[f[i][1]], d = v[f[i][2]], e = v[f[i][3]];
            quad(p, shade(c, shade[i]), a[0], a[1], a[2], b[0], b[1], b[2], d[0], d[1], d[2], e[0], e[1], e[2]);
        }
    }

    private static int shade(int c, float k) {
        int r = Math.min(255, (int) (((c >> 16) & 255) * k)), g = Math.min(255, (int) (((c >> 8) & 255) * k)), b = Math.min(255, (int) ((c & 255) * k));
        return r << 16 | g << 8 | b;
    }

    // ---- Rasengan: a white sphere of wound chakra swells round the blue core, then breaks into dust and rock ----

    private static void burst(Pen p, Random r, float age, float s) {
        if (age < 22) puff(p, 0, 0, 0, s * (0.38F - 0.1F * clamp((age - 14) / 8F)), age * 1.4F, 8, 12, 0x9CE0FF, 0x1C5CE0);
        if (age < 7) for (int i = 0; i < 7; i++) { // the ball tearing loose
            arc(p, s * (0.45F + 0.13F * i), s * 0.08F, i * 1.3F + age * 1.1F, 3.4F, rnd(r, 1.2F), i * 0.9F, 0, i % 2 == 0 ? PALE : SKY, 0.2F);
        }
        float R = s * 1.6F * out((age - 2) / 9F) * (1 + 0.08F * clamp((age - 11) / 12F));
        if (age >= 2 && age < 24) { // the shell: its slits wind round so the core shows through, and widen until it is gone
            float gap = 0.45F - 1.45F * clamp((age - 15) / 9F);
            int lat = 16, lon = 30;
            for (int i = 0; i < lat; i++) {
                float a0 = -1.5708F + 3.14159F * i / lat, a1 = -1.5708F + 3.14159F * (i + 1) / lat;
                for (int k = 0; k < lon; k++) {
                    float b0 = TAU * k / lon, b1 = TAU * (k + 1) / lon;
                    if (sin(b0 * 3 + a0 * 5 - age * 0.9F) > gap) continue;
                    int c = mix(0xC4D4E8, WHITE, clamp((float) i / lat * 1.3F));
                    quad(p, c, cos(a0) * cos(b0) * R, sin(a0) * R, cos(a0) * sin(b0) * R, cos(a0) * cos(b1) * R, sin(a0) * R, cos(a0) * sin(b1) * R,
                            cos(a1) * cos(b1) * R, sin(a1) * R, cos(a1) * sin(b1) * R, cos(a1) * cos(b0) * R, sin(a1) * R, cos(a1) * sin(b0) * R);
                }
            }
        }
        if (age >= 3 && age < 22) { // blue grey streaks racing over it
            float w = s * 0.07F * clamp((22 - age) / 8F);
            for (int i = 0; i < 9; i++) arc(p, R * 1.06F, w, i * 0.7F + age * 0.75F, 2.6F, rnd(r, 1.3F), i * 1.7F + age * 0.08F, 0, i % 3 == 0 ? 0x6C90D0 : 0xA8C0E4, 0);
        }
        float fade = clamp((36 - age) / 9F);
        for (int i = 0; i < 46; i++) { // grit thrown out
            float a = r.nextFloat() * TAU, up = rnd(r, 0.7F) + 0.3F, d = s * (0.5F + out(age / 14F) * (1.2F + r.nextFloat() * 1.8F));
            float size = s * (0.02F + r.nextFloat() * 0.035F) * fade;
            if (age > 2 && size > 0.01F) cube(p, cos(a) * d, up * d * 0.6F - s * 0.0025F * age * age / 4, sin(a) * d, size, age * 0.4F + i, i, 0x2C2824);
        }
        float t = age - 4;
        if (t > 0) for (int i = 0; i < 12; i++) { // brown dust rolling out underneath
            float a = i * TAU / 12 + rnd(r, 0.2F), d = s * (0.5F + out(t / 16F) * 1.7F);
            float size = s * (0.2F + r.nextFloat() * 0.2F) * out(t / 8F) * fade;
            if (size > 0.05F) puff(p, cos(a) * d, -s * 0.75F + t * s * 0.012F, sin(a) * d, size, i + t * 0.2F, 5, 8, 0xE0D4BC, 0x94826A);
        }
        float u = age - 15;
        if (u > 0) {
            for (int i = 0; i < 9; i++) { // the shell turning into clouds
                float a = i * 2.39996F, h = rnd(r, 0.8F), d = R * (0.6F + u * 0.025F);
                float size = s * (0.28F + r.nextFloat() * 0.22F) * out(u / 5F) * fade;
                if (size > 0.05F) puff(p, cos(a) * d, h * R * 0.6F + u * s * 0.015F, sin(a) * d, size, i + u * 0.2F, 6, 9, 0xEEEAE0, 0xAC9E88);
            }
        }
        if (age > 8) for (int i = 0; i < 12; i++) { // lumps of rock
            float a = r.nextFloat() * TAU, up = 0.09F + r.nextFloat() * 0.12F, sp = 0.05F + r.nextFloat() * 0.08F, q = age - 8;
            float size = s * (0.06F + r.nextFloat() * 0.1F) * fade;
            if (size > 0.02F) cube(p, cos(a) * s * (0.7F + q * sp), s * (-0.6F + up * q - 0.0045F * q * q), sin(a) * s * (0.7F + q * sp), size, q * 0.25F + i, q * 0.18F, i % 2 == 0 ? 0x8C745C : 0x6C5A48);
        }
    }

    // ---- thrown weapons -------------------------------------------------------

    /** A four pointed throwing star with a hole in the middle. */
    private static void star(Pen p, float R, float spin, float tilt, int body, int edge) {
        for (int i = 0; i < 4; i++) {
            float a = spin + i * TAU / 4;
            float[] in0 = turn(cos(a - 0.785F) * R * 0.12F, 0, sin(a - 0.785F) * R * 0.12F, tilt, 0), in1 = turn(cos(a + 0.785F) * R * 0.12F, 0, sin(a + 0.785F) * R * 0.12F, tilt, 0);
            float[] l = turn(cos(a - 0.785F) * R * 0.34F, 0, sin(a - 0.785F) * R * 0.34F, tilt, 0), h = turn(cos(a + 0.785F) * R * 0.34F, 0, sin(a + 0.785F) * R * 0.34F, tilt, 0);
            float[] tip = turn(cos(a) * R, 0, sin(a) * R, tilt, 0), mid = turn(cos(a) * R * 0.12F, 0, sin(a) * R * 0.12F, tilt, 0);
            quad(p, body, in0[0], in0[1], in0[2], l[0], l[1], l[2], tip[0], tip[1], tip[2], mid[0], mid[1], mid[2]);
            quad(p, edge, mid[0], mid[1], mid[2], tip[0], tip[1], tip[2], h[0], h[1], h[2], in1[0], in1[1], in1[2]);
        }
    }

    /** A blade pointing forward (+z), with a wrapped grip and a ring at the end. */
    private static void blade(Pen p, float len, float wide, int body, int edge, int grip) {
        quad(p, body, 0, 0, len, -wide, 0, len * 0.35F, 0, wide * 0.3F, 0, 0, wide * 0.3F, len * 0.35F);
        quad(p, edge, 0, 0, len, 0, wide * 0.3F, len * 0.35F, 0, wide * 0.3F, 0, wide, 0, len * 0.35F);
        float g = wide * 0.22F;
        needle(p, 0, 0, 0.02F, 0, 0, -len * 0.45F, g, grip);
        for (int i = 0; i < 6; i++) {
            float a = i * TAU / 6, b = (i + 1) * TAU / 6, cz = -len * 0.55F, o = wide * 0.5F, in = wide * 0.3F;
            quad(p, body, cos(a) * in, 0, cz + sin(a) * in, cos(a) * o, 0, cz + sin(a) * o, cos(b) * o, 0, cz + sin(b) * o, cos(b) * in, 0, cz + sin(b) * in);
        }
    }

    private static void weapon(Pen p, Random r, String kind, float age, float s) {
        s *= 1.35F; // big enough to read in flight
        switch (kind) {
            case "metalshuriken" -> star(p, s * 1.1F, age * 1.3F, 0.65F, 0x4A505C, 0xC4CCD8);
            case "papershuriken" -> star(p, s * 1.15F, age * 1.1F, 0.65F, 0xF4F2EA, 0xC8C4B8);
            case "boomerang" -> {
                float a = age * 1.2F, R = s * 1.4F, w = s * 0.28F;
                for (int i = 0; i < 2; i++) {
                    float b = a + i * 1.75F, px = -sin(b) * w, pz = cos(b) * w;
                    quad(p, i == 0 ? 0xB07840 : 0x8C5C30, px, 0, pz, cos(b) * R + px * 0.5F, 0, sin(b) * R + pz * 0.5F,
                            cos(b) * R - px * 0.5F, 0, sin(b) * R - pz * 0.5F, -px, 0, -pz);
                }
            }
            case "puppetblades" -> { // blades from the puppets, wet with poison
                blade(p, s * 1.6F, s * 0.3F, 0x54505C, 0x9C58B8, 0x382C28);
                needle(p, s * 0.5F, -s * 0.3F, -s * 0.4F, s * 0.5F, -s * 0.3F, s * 0.9F, s * 0.07F, 0x7C3C98);
                needle(p, -s * 0.55F, s * 0.25F, -s * 0.6F, -s * 0.55F, s * 0.25F, s * 0.6F, s * 0.07F, 0x6C6470);
            }
            default -> { // a scroll's worth of different weapons: each one thrown is another kind
                switch (r.nextInt(5)) {
                    case 0 -> blade(p, s * 1.3F, s * 0.34F, 0x3C4048, 0xA8B0BC, 0xC8B890); // kunai
                    case 1 -> star(p, s * 1.1F, age * 1.3F, 0.65F, 0x4A505C, 0xC4CCD8);
                    case 2 -> blade(p, s * 2.4F, s * 0.22F, 0xB8C0CC, 0xF0F4F8, 0x702828); // sword
                    case 3 -> { // spiked ball, tumbling
                        float a = age * 0.6F;
                        cube(p, 0, 0, 0, s * 0.34F, a, a * 0.7F, 0x3C3C44);
                        for (int i = 0; i < 12; i++) {
                            float[] d = turn(cos(i * 2.4F) * sin(i + 0.5F), cos(i + 0.5F), sin(i * 2.4F) * sin(i + 0.5F), a, a * 0.7F);
                            needle(p, 0, 0, 0, d[0] * s * 0.85F, d[1] * s * 0.85F, d[2] * s * 0.85F, s * 0.09F, 0x9098A4);
                        }
                    }
                    default -> { // sickle on a pole, wheeling
                        float a = age * 0.9F, L = s * 1.5F;
                        needle(p, -cos(a) * L, 0, -sin(a) * L, cos(a) * L, 0, sin(a) * L, s * 0.09F, 0x6C4C30);
                        for (int i = 0; i < 6; i++) {
                            float b0 = a + i * 0.28F, b1 = a + (i + 1) * 0.28F, w0 = s * 0.3F * (1 - i / 6F), w1 = s * 0.3F * (1 - (i + 1) / 6F);
                            quad(p, 0xB8C0CC, cos(b0) * L, 0, sin(b0) * L, cos(b1) * L, 0, sin(b1) * L,
                                    cos(b1) * (L - w1), 0, sin(b1) * (L - w1), cos(b0) * (L - w0), 0, sin(b0) * (L - w0));
                        }
                    }
                }
            }
        }
    }

    // ---- the ground is carved in a spiral and rocks are thrown up -------------

    private static void ground(Pen p, Random r, float age, float s) {
        float grow = out(age / 7F), keep = clamp((80 - age) / 16F);
        float R = s * 3F * grow;
        // carved spiral grooves: a dark trench with a pale broken edge
        for (int arm = 0; arm < 6; arm++) {
            int n = 22;
            for (int i = 0; i < n; i++) {
                float u0 = (float) i / n, u1 = (float) (i + 1) / n;
                float a0 = arm * TAU / 6 + u0 * 3.4F, a1 = arm * TAU / 6 + u1 * 3.4F;
                float d0 = 0.15F + R * u0, d1 = 0.15F + R * u1;
                float w0 = s * 0.34F * sin(u0 * 2.9F + 0.2F) * keep, w1 = s * 0.34F * sin(u1 * 2.9F + 0.2F) * keep;
                quad(p, 0x1C130C, cos(a0) * d0, 0.03F, sin(a0) * d0, cos(a0 + w0 / d0) * d0, 0.03F, sin(a0 + w0 / d0) * d0,
                        cos(a1 + w1 / d1) * d1, 0.03F, sin(a1 + w1 / d1) * d1, cos(a1) * d1, 0.03F, sin(a1) * d1);
                quad(p, 0xB89468, cos(a0) * d0, 0.03F, sin(a0) * d0, cos(a0) * d0, 0.03F + 0.12F * w0 / s * 3, sin(a0) * d0,
                        cos(a1) * d1, 0.03F + 0.12F * w1 / s * 3, sin(a1) * d1, cos(a1) * d1, 0.03F, sin(a1) * d1);
            }
        }
        // broken slabs pushed up around the rim
        for (int i = 0; i < 18; i++) {
            float a = i * TAU / 18 + rnd(r, 0.15F), d = R * (0.92F + rnd(r, 0.12F));
            float h = s * (0.35F + r.nextFloat() * 0.75F) * out((age - 1) / 5F) * keep, w = s * (0.22F + r.nextFloat() * 0.18F);
            if (h <= 0.02F) continue;
            float ox = cos(a), oz = sin(a), tx = -oz * w, tz = ox * w;
            float bx = ox * d, bz = oz * d, cx = ox * (d + h * 0.6F), cz = oz * (d + h * 0.6F);
            int c = i % 3 == 0 ? 0x8C8278 : i % 3 == 1 ? 0x7A5230 : 0x5C3E24;
            quad(p, c, bx - tx, 0, bz - tz, bx + tx, 0, bz + tz, cx + tx * 0.4F, h, cz + tz * 0.4F, cx - tx * 0.6F, h * 0.8F, cz - tz * 0.6F);
            quad(p, shade(c, 0.65F), bx - tx, 0, bz - tz, cx - tx * 0.6F, h * 0.8F, cz - tz * 0.6F, ox * (d + w * 2), 0, oz * (d + w * 2), ox * (d + w * 2), 0, oz * (d + w * 2));
            quad(p, shade(c, 1.2F), bx + tx, 0, bz + tz, cx + tx * 0.4F, h, cz + tz * 0.4F, ox * (d + w * 2), 0, oz * (d + w * 2), ox * (d + w * 2), 0, oz * (d + w * 2));
        }
        // lumps thrown into the air, falling back
        for (int i = 0; i < 26; i++) {
            float a = r.nextFloat() * TAU, v = 0.05F + r.nextFloat() * 0.14F, up = 0.2F + r.nextFloat() * 0.34F, size = s * (0.05F + r.nextFloat() * 0.1F) * keep;
            float t = Math.min(age, up * 2 / 0.032F);
            float d = R * 0.35F + v * t * s, y = up * t - 0.016F * t * t;
            if (size > 0.01F) cube(p, cos(a) * d, Math.max(size, y * s + size), sin(a) * d, size, t * 0.35F + i, t * 0.27F, i % 2 == 0 ? 0x6E4A2A : 0x8A8076);
        }
        // a ring of dust rolling outward
        if (age < 18) for (int i = 0; i < 36; i++) {
            float a = i * TAU / 36 + rnd(r, 0.1F), d = s * (1 + out(age / 18F) * 3.4F) + rnd(r, 0.3F);
            float h = s * 0.2F * (1 - age / 18F);
            if (h > 0.015F) cube(p, cos(a) * d, h, sin(a) * d, h, i + age * 0.2F, i * 2F, i % 2 == 0 ? 0xD8C8A8 : 0xB8A488);
        }
    }

    // ---- Rasenshuriken: a thick disc of white wind, then a churning white dome ----

    /** A thick tapering stroke of wind that curls outward, with a torn outer edge, like a brush stroke. */
    private static void stroke(Pen p, float r0, float r1, float start, float sweep, float width, float y0, float rise, int c, int edge) {
        int n = 16;
        float[] prev = null;
        for (int i = 0; i <= n; i++) {
            float u = (float) i / n, a = start + sweep * u, d = r0 + (r1 - r0) * (float) Math.pow(u, 0.8F);
            float w = width * sin(3.14159F * (float) Math.pow(u, 0.65F)) * (i % 3 == 0 ? 1.35F : 0.85F);
            float y = y0 + rise * u * u;
            float[] now = {cos(a) * (d - w * 0.35F), y, sin(a) * (d - w * 0.35F), cos(a) * d, y + w * 0.3F, sin(a) * d, cos(a) * (d + w), y, sin(a) * (d + w)};
            if (prev != null) {
                quad(p, c, prev[0], prev[1], prev[2], prev[3], prev[4], prev[5], now[3], now[4], now[5], now[0], now[1], now[2]);
                quad(p, edge, prev[3], prev[4], prev[5], prev[6], prev[7], prev[8], now[6], now[7], now[8], now[3], now[4], now[5]);
            }
            prev = now;
        }
    }

    /** A lumpy ball of vapour: white on top, blue grey below. */
    private static void puff(Pen p, float x, float y, float z, float R, float phase, int lat, int lon, int top, int low) {
        float[][][] v = new float[lat + 1][lon + 1][];
        for (int i = 0; i <= lat; i++) {
            float a = -1.5708F + 3.14159F * i / lat;
            for (int j = 0; j <= lon; j++) {
                float b = TAU * (j % lon) / lon;
                float k = R * (1 + 0.13F * sin(b * 3 + a * 4 + phase) + 0.09F * sin(b * 5 - a * 7 - phase * 1.4F));
                v[i][j] = new float[]{x + cos(a) * cos(b) * k, y + sin(a) * k, z + cos(a) * sin(b) * k};
            }
        }
        for (int i = 0; i < lat; i++) {
            float t = clamp((i + 0.5F) / lat * 1.25F);
            for (int j = 0; j < lon; j++) {
                float tt = clamp(t * 0.85F + 0.12F * sin(j * 2.1F + i * 1.3F + phase) + 0.1F * sin(j * 0.9F - i * 2.7F));
                int c = mix(low, top, tt);
                float[] a = v[i][j], b = v[i][j + 1], d = v[i + 1][j + 1], e = v[i + 1][j];
                quad(p, c, a[0], a[1], a[2], b[0], b[1], b[2], d[0], d[1], d[2], e[0], e[1], e[2]);
            }
        }
    }

    private static int mix(int a, int b, float t) {
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return r << 16 | g << 8 | bl;
    }

    /** In the hand and in flight. heavy is the Tailed Beast version with its dark purple heart. */
    private static void disc(Pen p, Random r, float age, float s, boolean heavy) {
        float spin = age * 0.85F;
        if (heavy) {
            puff(p, 0, 0, 0, s * 0.62F, age * 0.4F, 9, 14, 0x6A2468, 0x240A2C);
            for (int i = 0; i < 4; i++) arc(p, s * 0.7F, s * 0.09F, i * 1.6F + age * 0.6F, 2.2F, 0.5F + i * 0.5F, i * 1.9F, 0, 0xC02860, 0);
        } else {
            puff(p, 0, 0, 0, s * 0.36F, age * 0.8F, 8, 12, 0xF4FFFF, 0x8CDCF0);
        }
        // four thick blades of wind, with torn pale edges
        for (int i = 0; i < 4; i++) {
            float a = spin + i * TAU / 4;
            stroke(p, s * 0.4F, s * 2.3F, a, 2.1F, s * 0.62F, 0, s * 0.12F, WHITE, 0xD4E4E4);
            stroke(p, s * 0.5F, s * 1.7F, a + 0.7F, 1.8F, s * 0.3F, s * 0.14F, 0, 0xE8F4F4, 0xBCD8DC);
            stroke(p, s * 0.5F, s * 1.6F, a + 0.4F, 1.7F, s * 0.26F, -s * 0.14F, 0, 0xC8E0E4, 0xA4C4CC);
        }
        if (heavy) for (int k = 0; k < 7; k++) { // the other clones' orbs flying alongside
            float a = k * TAU / 7 + 0.3F, bob = sin(age * 0.3F + k * 2);
            float ox = cos(a) * s * 2.9F, oy = s * (0.5F + 0.45F * sin(a * 2) + 0.1F * bob), oz = sin(a) * s * 2.9F;
            puff(p, ox, oy, oz, s * 0.3F, age * 0.4F + k, 7, 10, 0x6A2468, 0x240A2C);
            for (int i = 0; i < 2; i++) {
                float[] prev = null;
                for (int j = 0; j <= 10; j++) {
                    float u = j / 10F, b = spin + i * 3.14159F + k + 2.4F * u, d = s * (0.3F + 0.6F * u), w = s * 0.24F * sin(3.14159F * u);
                    float[] now = {ox + cos(b) * d, oy, oz + sin(b) * d, ox + cos(b) * (d + w), oy, oz + sin(b) * (d + w)};
                    if (prev != null) quad(p, WHITE, prev[0], prev[1], prev[2], prev[3], prev[4], prev[5], now[3], now[4], now[5], now[0], now[1], now[2]);
                    prev = now;
                }
            }
        }
        // shreds left behind
        for (int i = 0; i < 26; i++) {
            float a = r.nextFloat() * TAU + spin * 0.7F, d = s * (1.2F + r.nextFloat() * 1.6F);
            arc(p, d, s * 0.04F, a, 0.5F + r.nextFloat() * 0.5F, rnd(r, 0.12F), 0, rnd(r, s * 0.2F), i % 2 == 0 ? WHITE : 0xBCDCE0, 0.05F);
        }
    }

    private static void storm(Pen p, Random r, float age, float s, boolean heavy) {
        float floor = -Math.min(1F, s * 0.25F);
        if (age < 15) { // the bloom: a bright heart and great strokes of wind curling out of it
            float t = out(age / 12F), keep = clamp((15 - age) / 4F);
            puff(p, 0, 0, 0, s * 0.3F * (0.4F + t) * keep, age, 9, 14, WHITE, heavy ? 0x9A5A9A : 0xA8E4F4);
            for (int i = 0; i < 9; i++) {
                float a = i * TAU / 9 + age * 0.33F;
                stroke(p, s * 0.2F, s * (0.5F + 1.05F * t), a, 2.3F, s * 0.3F * keep, rnd(r, s * 0.06F), s * (0.05F + r.nextFloat() * 0.45F) * t, WHITE, 0xC4DCE0);
                stroke(p, s * 0.25F, s * (0.4F + 0.7F * t), a + 0.35F, 2.0F, s * 0.13F * keep, floor * 0.5F, s * 0.1F, 0xE4F4F6, 0x9CCCD8);
            }
            for (int i = 1; i <= 3; i++) { // ripples running over the ground
                float u = clamp(age / 13F - i * 0.12F);
                if (u > 0) arc(p, s * (0.4F + u * (0.6F + i * 0.45F)), s * 0.05F * (1 - u * 0.7F), 0, TAU * 1.01F, 0, 0, floor, 0xF0F4F0, 0);
            }
            if (age < 9) return;
        }
        // the dome
        float grow = out((age - 9) / 9F), burst = clamp((age - 54) / 18F);
        float R = s * grow * (1 + 0.025F * sin(age * 1.3F) + burst * 0.35F);
        float solid = R * (1 - burst * burst);
        if (solid > 0.05F) puff(p, 0, floor + solid * 0.3F, 0, solid * 0.86F, age * 0.17F, 18, 28, WHITE, heavy ? 0x9C94AC : 0xA9BCBA);
        if (heavy && solid > 0.05F) for (int k = 0; k < 4; k++) { // neighbouring blasts swelling into one another
            float a = k * TAU / 4 + 0.6F, size = solid * (0.46F + 0.06F * sin(age * 0.5F + k * 2));
            puff(p, cos(a) * solid * 0.85F, floor + size * 0.35F, sin(a) * solid * 0.85F, size, k * 2 + age * 0.2F, 11, 18, WHITE, 0x9C94AC);
        }
        // billows rolling over its skin and piling round the foot
        for (int i = 0; i < 26; i++) {
            float a = i * 2.39996F + age * 0.012F, h = i < 14 ? r.nextFloat() * 0.12F : 0.25F + r.nextFloat() * 0.7F;
            float ring = (float) Math.sqrt(Math.max(0, 1 - h * h)) * (i < 14 ? 1.02F : 0.78F) * (1 + burst * (0.5F + r.nextFloat() * 0.5F));
            float size = R * (0.16F + r.nextFloat() * 0.13F) * (1 - burst);
            if (size > 0.05F) puff(p, cos(a) * ring * R, floor + h * R * 1.05F + burst * R * 0.35F, sin(a) * ring * R, size, i + age * 0.25F, 6, 9, WHITE, heavy ? 0xA49CB4 : 0xB4C6C2);
        }
        // jagged threads of chakra racing round inside the vapour
        for (int i = 0; i < 22; i++) {
            float a = r.nextFloat() * TAU + age * (i % 2 == 0 ? 0.22F : -0.17F), h = r.nextFloat() * 0.85F;
            float px = 0, py = 0, pz = 0;
            for (int k = 0; k <= 6; k++) {
                float hk = clamp(h + (k % 2 == 0 ? 0.09F : -0.05F) + k * 0.012F), ak = a + k * 0.13F;
                float d = R * 1.04F * (float) Math.sqrt(Math.max(0, 1 - hk * hk));
                float x = cos(ak) * d, y = floor + R * 0.3F + (hk - 0.2F) * R * 0.95F, z = sin(ak) * d;
                if (k > 0 && solid > 0.3F) needle(p, px, py, pz, x, y, z, s * 0.012F, i % 3 == 0 ? (heavy ? 0x6C3C7C : 0x6FB4C4) : 0xC4D8D8);
                px = x;
                py = y;
                pz = z;
            }
        }
        // the ground wave: tall torn spikes thrown up around it
        for (int i = 0; i < 40; i++) {
            float a = i * TAU / 40 + rnd(r, 0.08F), d = R * (1.1F + r.nextFloat() * 0.25F) + burst * s * 0.5F;
            float h = s * (0.2F + r.nextFloat() * 0.5F) * grow * (1 - burst) * (0.75F + 0.25F * sin(age * 1.7F + i * 2.3F));
            if (h <= 0.04F) continue;
            float w = s * 0.07F, tx = -sin(a) * w, tz = cos(a) * w, ox = cos(a), oz = sin(a);
            quad(p, i % 3 == 0 ? 0xD4E4E2 : WHITE, ox * d - tx, floor, oz * d - tz, ox * d + tx, floor, oz * d + tz,
                    ox * (d + h * 0.55F) + tx * 0.15F, floor + h, oz * (d + h * 0.55F) + tz * 0.15F,
                    ox * (d + h * 0.2F) - tx * 0.5F, floor + h * 0.55F, oz * (d + h * 0.2F) - tz * 0.5F);
        }
        // earth torn loose
        float fly = age - 11;
        if (fly > 0) for (int i = 0; i < 34; i++) {
            float a = r.nextFloat() * TAU, up = 0.03F + r.nextFloat() * 0.07F, sp = 0.012F + r.nextFloat() * 0.03F;
            float d = s * (0.8F + fly * sp), y = floor + s * (up * fly - 0.0016F * fly * fly), size = s * (0.015F + r.nextFloat() * 0.035F) * (1 - burst);
            if (y > floor && size > 0.02F) cube(p, cos(a) * d, y, sin(a) * d, size, fly * 0.3F + i, fly * 0.2F, i % 2 == 0 ? 0x4C4038 : 0x6E665C);
        }
    }
}
