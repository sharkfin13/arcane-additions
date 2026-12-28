package com.arcane.additions.anime;

import java.util.Random;

/** What the Rasengan family does when it lands. Plain geometry with no game classes, so it can be previewed outside the game. */
public final class FxImpact {
    private FxImpact() {}

    public interface Pen {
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
        if (age < 24) ball(p, 0, 0, 0, s * (0.4F - 0.15F * clamp((age - 16) / 8F)), 0xB8ECFF, 0x1C5CE0);
        float R = s * 1.6F * out((age - 1) / 9F);
        float fill = 0.62F * (1 - clamp((age - 16) / 12F)); // ribbons thin out and vanish
        if (age >= 1 && age < 28) {
            swirl(p, 0, R, 9, age * 0.55F, 1.9F, fill, WHITE, 0xC8E4FF);
            for (int i = 0; i < 3; i++) arc(p, R * 1.1F, R * 0.025F, age * (0.5F + 0.1F * i), TAU * 1.01F, 0.3F + 0.5F * i, i * 2.1F, 0, i == 1 ? SKY : WHITE, 0);
        }
        for (int i = 0; i < 2; i++) { // round shock rings
            float u = clamp((age - 2 - i * 6) / 20F);
            if (u > 0 && u < 1) ring(p, 0, -s * 0.8F, 0, s * (0.6F + u * (2.6F + i)), s * 0.14F * (1 - u), i == 0 ? WHITE : SKY);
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
        if (R < 0.05F || keep <= 0) return;
        // a perfectly round crater: even circles with a smooth spiral between them
        ring(p, 0, 0.03F, 0, R, s * 0.2F * keep, 0x2A1E14);
        ring(p, 0, 0.04F, 0, R * 1.06F, s * 0.08F * keep, 0xB89468);
        ring(p, 0, 0.03F, 0, R * 0.62F, s * 0.1F * keep, 0x2A1E14);
        ring(p, 0, 0.03F, 0, R * 0.28F, s * 0.08F * keep, 0x2A1E14);
        for (int arm = 0; arm < 4; arm++) {
            int n = 40;
            for (int i = 0; i < n; i++) {
                float u0 = (float) i / n, u1 = (float) (i + 1) / n;
                float a0 = arm * TAU / 4 + u0 * 3.4F, a1 = arm * TAU / 4 + u1 * 3.4F;
                float d0 = R * u0, d1 = R * u1;
                float w0 = s * 0.14F * sin(u0 * 3.14159F) * keep, w1 = s * 0.14F * sin(u1 * 3.14159F) * keep;
                quad(p, 0x2A1E14, cos(a0) * (d0 - w0), 0.035F, sin(a0) * (d0 - w0), cos(a0) * (d0 + w0), 0.035F, sin(a0) * (d0 + w0),
                        cos(a1) * (d1 + w1), 0.035F, sin(a1) * (d1 + w1), cos(a1) * (d1 - w1), 0.035F, sin(a1) * (d1 - w1));
            }
        }
    }

    // ---- Rasenshuriken: a thick disc of white wind, then a churning white dome ----

    /** A thick tapering stroke of wind that curls outward, with a torn outer edge, like a brush stroke. */
    private static void stroke(Pen p, float r0, float r1, float start, float sweep, float width, float y0, float rise, int c, int edge) {
        int n = 28;
        float[] prev = null;
        for (int i = 0; i <= n; i++) {
            float u = (float) i / n, a = start + sweep * u, d = r0 + (r1 - r0) * (float) Math.pow(u, 0.8F);
            float w = width * sin(3.14159F * (float) Math.pow(u, 0.65F));
            float y = y0 + rise * u * u;
            float[] now = {cos(a) * (d - w * 0.35F), y, sin(a) * (d - w * 0.35F), cos(a) * d, y + w * 0.3F, sin(a) * d, cos(a) * (d + w), y, sin(a) * (d + w)};
            if (prev != null) {
                quad(p, c, prev[0], prev[1], prev[2], prev[3], prev[4], prev[5], now[3], now[4], now[5], now[0], now[1], now[2]);
                quad(p, edge, prev[3], prev[4], prev[5], prev[6], prev[7], prev[8], now[6], now[7], now[8], now[3], now[4], now[5]);
            }
            prev = now;
        }
    }

    /** A true smooth ball, lighter on top. */
    private static void ball(Pen p, float x, float y, float z, float R, int top, int low) {
        int lat = R < 0.6F ? 10 : 20, lon = lat * 9 / 5;
        for (int i = 0; i < lat; i++) {
            float a0 = -1.5708F + 3.14159F * i / lat, a1 = -1.5708F + 3.14159F * (i + 1) / lat;
            int c = mix(low, top, clamp((i + 0.5F) / lat * 1.2F));
            float r0 = cos(a0) * R, r1 = cos(a1) * R, y0 = y + sin(a0) * R, y1 = y + sin(a1) * R;
            for (int j = 0; j < lon; j++) {
                float b0 = TAU * j / lon, b1 = TAU * (j + 1) / lon;
                quad(p, c, x + cos(b0) * r0, y0, z + sin(b0) * r0, x + cos(b1) * r0, y0, z + sin(b1) * r0,
                        x + cos(b1) * r1, y1, z + sin(b1) * r1, x + cos(b0) * r1, y1, z + sin(b0) * r1);
            }
        }
    }

    /** A flat, perfectly round band. */
    private static void ring(Pen p, float x, float y, float z, float R, float w, int c) {
        for (int i = 0; i < 64; i++) {
            float a = TAU * i / 64, b = TAU * (i + 1) / 64;
            quad(p, c, x + cos(a) * (R - w), y, z + sin(a) * (R - w), x + cos(a) * R, y, z + sin(a) * R,
                    x + cos(b) * R, y, z + sin(b) * R, x + cos(b) * (R - w), y, z + sin(b) * (R - w));
        }
    }

    /** Smooth ribbons winding from pole to pole; fill is how much of the sphere they cover (0 to 1). */
    private static void swirl(Pen p, float y, float R, int n, float spin, float twist, float fill, int c0, int c1) {
        if (fill <= 0.02F) return;
        int lat = 20;
        for (int k = 0; k < n; k++) {
            int c = k % 2 == 0 ? c0 : c1;
            for (int i = 0; i < lat; i++) {
                float a0 = -1.5708F + 3.14159F * i / lat, a1 = -1.5708F + 3.14159F * (i + 1) / lat;
                float b0 = TAU * k / n + twist * a0 + spin, b1 = TAU * k / n + twist * a1 + spin, w = TAU / n * fill;
                for (int j = 0; j < 3; j++) {
                    float u = w * j / 3, v = w * (j + 1) / 3;
                    quad(p, c, cos(a0) * cos(b0 + u) * R, y + sin(a0) * R, cos(a0) * sin(b0 + u) * R, cos(a0) * cos(b0 + v) * R, y + sin(a0) * R, cos(a0) * sin(b0 + v) * R,
                            cos(a1) * cos(b1 + v) * R, y + sin(a1) * R, cos(a1) * sin(b1 + v) * R, cos(a1) * cos(b1 + u) * R, y + sin(a1) * R, cos(a1) * sin(b1 + u) * R);
                }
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
        ball(p, 0, 0, 0, s * (heavy ? 0.6F : 0.4F), heavy ? 0x6A2468 : 0xFFFFFF, heavy ? 0x240A2C : 0x8CDCF0);
        for (int i = 0; i < 4; i++) { // four even blades
            float a = spin + i * TAU / 4;
            stroke(p, s * 0.4F, s * 2.2F, a, 1.9F, s * 0.55F, 0, 0, WHITE, 0xC8E8F4);
        }
        ring(p, 0, 0, 0, s * 2.35F, s * 0.08F, WHITE);
        ring(p, 0, 0, 0, s * 1.55F, s * 0.04F, 0xBCE4F0);
        if (heavy) for (int k = 0; k < 8; k++) { // the other clones' orbs, evenly round the main one
            float a = k * TAU / 8 + age * 0.05F;
            float ox = cos(a) * s * 3.2F, oz = sin(a) * s * 3.2F;
            ball(p, ox, s * 0.3F, oz, s * 0.32F, 0x6A2468, 0x240A2C);
            ring(p, ox, s * 0.3F, oz, s * 0.7F, s * 0.07F, WHITE);
        }
    }

    private static void storm(Pen p, Random r, float age, float s, boolean heavy) {
        float floor = -Math.min(1F, s * 0.25F);
        int pale = heavy ? 0xD8C8E8 : 0xC8ECF8, deep = heavy ? 0x8C64B0 : 0x78B8E0;
        if (age < 12) { // a small ball of wind with round ripples spreading from it
            float t = out(age / 10F);
            ball(p, 0, 0, 0, s * (0.12F + 0.3F * t), WHITE, pale);
            for (int i = 0; i < 4; i++) stroke(p, s * 0.2F, s * (0.5F + t), i * TAU / 4 + age * 0.5F, 2.0F, s * 0.2F * (1 - age / 12F), 0, 0, WHITE, pale);
            for (int i = 1; i <= 3; i++) ring(p, 0, floor, 0, s * t * (0.4F + 0.3F * i), s * 0.03F, pale);
            return;
        }
        // one clean sphere that swells, holds, then thins into ribbons and is gone
        float grow = out((age - 12) / 8F), end = clamp((age - 56) / 16F);
        float R = s * grow * (1 + 0.12F * end);
        float y = floor + R * 0.35F;
        if (end <= 0) ball(p, 0, y, 0, R * 0.9F, WHITE, pale);
        else {
            swirl(p, y, R * 0.9F, 12, age * 0.12F, 1.6F, 1 - end, WHITE, pale);
        }
        swirl(p, y, R, 6, age * 0.22F, 2.2F, 0.16F * (1 - end), WHITE, deep);
        // round rings turning about it
        for (int i = 0; i < 3; i++) arc(p, R * (1.12F + 0.1F * i), R * 0.025F * (1 - end), age * (0.2F + 0.05F * i), TAU * 1.01F, 0.25F + 0.4F * i, i * 2.1F + age * 0.04F, y, i == 1 ? deep : WHITE, 0);
        // perfect circles running out over the ground
        for (int i = 0; i < 3; i++) {
            float u = clamp((age - 12 - i * 5) / 18F);
            if (u > 0 && u < 1) ring(p, 0, floor, 0, R * (1 + u * (0.9F + 0.3F * i)), s * 0.09F * (1 - u), i == 1 ? deep : WHITE);
        }
        if (heavy && end < 1) ring(p, 0, floor, 0, R * 1.25F, s * 0.06F * (1 - end), deep);
    }
}
