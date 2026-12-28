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
            case "shurikenstorm" -> storm(p, r, age, s);
            default -> { return false; }
        }
        return true;
    }

    static void lights(Pen p, String kind, float age, float s) {
        switch (kind) {
            case "rasenburst" -> {
                float live = clamp(1 - (age - 14) / 10F);
                p.light("glow", 0, s * (1F + out(age / 5F) * 1.3F), 0, DEEP, 0.7F * live, false);
                if (age < 5) p.light("glow", 0, s * 2.8F, 0, PALE, 0.7F * (1 - age / 5F), false);
                p.light("swirl", 0, s * 2.4F * out(age / 6F), age * 61, SKY, 0.4F * live, false);
                p.light("ring", 0, s * 5F * out(age / 12F), 0, SKY, clamp(1 - age / 12F), true);
            }
            case "shurikenstorm" -> {
                if (age < 58) {
                    float R = s * out((age - 6) / 10F);
                    if (age < 10) p.light("glow", 0, s * (0.4F + age / 7F), 0, WHITE, age / 10F, false);
                    p.light("glow", 0, R * 1.35F, 0, TEAL, 0.22F, false);
                    p.light("glow", 0, R * 0.4F, 0, PALE, 0.55F, false);
                    p.light("swirl", 0, R * 1.2F, age * 43, TEAL, 0.3F, false);
                } else {
                    float t = (age - 58) / 14F;
                    p.light("glow", 0, s * (1 + 2.5F * out(t)), 0, PALE, 0.55F * clamp(1 - t), false);
                    p.light("ring", 0, s * 3F * out(t), 0, TEAL, 0.6F * clamp(1 - t), false);
                }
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

    // ---- Rasengan: the ball bursts open into a screaming spiral ---------------

    private static void burst(Pen p, Random r, float age, float s) {
        float R = s * 1.7F * out(age / 6F) * (1 + Math.max(0, age - 12) * 0.045F);
        float live = clamp(1 - (age - 13) / 11F);
        // white hot middle
        float core = s * 0.55F * clamp(1 - age / 16F);
        if (core > 0.02F) orb(p, core, age, WHITE);
        // thick bands wound round each other in every direction
        int[] col = {WHITE, SKY, DEEP, PALE, SKY, DEEP};
        for (int i = 0; i < 15; i++) {
            float tilt = rnd(r, 1.5F), yaw = r.nextFloat() * TAU, spin = (i % 2 == 0 ? 1 : -1) * (0.75F + r.nextFloat() * 0.4F);
            float rr = R * (0.45F + 0.55F * r.nextFloat());
            arc(p, rr, s * 0.2F * live, yaw + age * spin, 3.6F, tilt, yaw, 0, col[i % col.length], 0.18F);
        }
        // the spiral is seen clearest along the ground plane
        for (int i = 0; i < 5; i++) arc(p, R * 0.55F, s * 0.24F * live, i * TAU / 5 - age * 0.8F, 2.6F, 0.12F, 0, 0, i % 2 == 0 ? WHITE : SKY, 1.1F);
        // splinters of chakra flying off
        float fly = age - 3;
        if (fly > 0) for (int i = 0; i < 44; i++) {
            float y = rnd(r, 0.75F), a = r.nextFloat() * TAU + age * 0.12F, h = (float) Math.sqrt(1 - y * y);
            float d = R * 0.7F + fly * s * (0.14F + r.nextFloat() * 0.2F), len = s * (0.5F + r.nextFloat() * 0.7F) * live;
            if (len > 0.03F) needle(p, cos(a) * h * d, y * d, sin(a) * h * d, cos(a - 0.18F) * h * (d + len), y * (d + len), sin(a - 0.18F) * h * (d + len),
                    s * 0.055F * live, i % 3 == 0 ? DEEP : i % 3 == 1 ? WHITE : SKY);
        }
        // two solid shock rings
        float t = out(age / 11F);
        if (age < 13) {
            arc(p, s * 4.2F * t, s * 0.3F * (1 - age / 13F), 0, TAU * 1.02F, 0, 0, 0, PALE, 0);
            arc(p, s * 2.8F * t, s * 0.18F * (1 - age / 13F), 1, TAU * 1.02F, 0.9F, age * 0.2F, 0, SKY, 0);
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

    // ---- Rasenshuriken: folds into a point, then a dome of countless blades ----

    private static void storm(Pen p, Random r, float age, float s) {
        if (age < 9) { // the four great blades close in on the impact point
            float t = age / 9F, R = s * 1.5F * (1 - t * t) + 0.3F;
            for (int i = 0; i < 4; i++) {
                arc(p, R, s * 0.3F * (1 - t * 0.6F), i * TAU / 4 + age * 0.9F, 1.5F, 0.05F, 0, 0, WHITE, -0.45F);
                arc(p, R * 1.08F, s * 0.14F, i * TAU / 4 + age * 0.9F - 0.3F, 1.5F, 0.05F, 0, 0, TEAL, -0.45F);
            }
            orb(p, s * 0.14F * (1 + t), age, WHITE);
            return;
        }
        int[] col = {WHITE, MINT, TEAL, PALE, SKY};
        if (age < 58) {
            float R = s * out((age - 7) / 10F) * (1 + 0.03F * sin(age * 1.9F)) * (age > 52 ? 1 - (age - 52) / 8F : 1);
            orb(p, s * 0.12F, age, WHITE);
            // bands that trace the skin of the sphere
            for (int i = 0; i < 22; i++) {
                float tilt = rnd(r, 1.55F), yaw = r.nextFloat() * TAU, spin = (i % 2 == 0 ? 1 : -1) * (0.35F + r.nextFloat() * 0.45F);
                float y = rnd(r, 0.8F);
                arc(p, R * (float) Math.sqrt(1 - y * y * 0.6F), s * 0.055F, yaw + age * spin, 1.9F + r.nextFloat() * 1.6F, tilt * 0.45F, yaw + age * spin * 0.15F,
                        y * R * 0.6F, col[i % col.length], 0.04F);
            }
            // countless needle sized blades
            for (int i = 0; i < 170; i++) {
                float y = rnd(r, 1F), h = (float) Math.sqrt(Math.max(0, 1 - y * y)), d = R * (0.2F + 0.95F * (float) Math.cbrt(r.nextFloat()));
                float a = r.nextFloat() * TAU + age * (0.3F + r.nextFloat() * 0.3F) * (i % 4 == 0 ? -1 : 1);
                float lean = rnd(r, 0.25F), len = s * (0.07F + r.nextFloat() * 0.13F) / Math.max(0.5F, d);
                needle(p, cos(a) * h * d, y * d, sin(a) * h * d, cos(a + len) * h * d, y * d + lean * s * 0.3F, sin(a + len) * h * d, s * 0.018F, col[i % col.length]);
            }
            // the great blades still turning through the middle
            for (int i = 0; i < 4; i++) arc(p, R * 0.5F, s * 0.17F, i * TAU / 4 + age * 0.75F, 1.6F, 0.1F, 0, 0, WHITE, 0.9F);
            // the wind scrapes along the floor below
            for (int i = 0; i < 6; i++) arc(p, R * 1.08F, s * 0.07F, i * TAU / 6 - age * 0.3F, 0.8F, 0, 0, -R * 0.55F, MINT, 0.12F);
            return;
        }
        // the last burst
        float t = (age - 58) / 14F, k = clamp(1 - t);
        float R = s * (0.3F + 1.9F * out(t));
        arc(p, R, s * 0.22F * k, 0, TAU * 1.02F, 0, 0, 0, WHITE, 0);
        arc(p, R * 0.85F, s * 0.14F * k, 0, TAU * 1.02F, 1.57F, 0, 0, TEAL, 0);
        arc(p, R * 0.85F, s * 0.14F * k, 0, TAU * 1.02F, 1.57F, 1.57F, 0, MINT, 0);
        for (int i = 0; i < 90; i++) {
            float y = rnd(r, 1F), a = r.nextFloat() * TAU, h = (float) Math.sqrt(Math.max(0, 1 - y * y));
            float d = R * (0.6F + r.nextFloat() * 0.6F), len = s * 0.45F * k;
            if (len > 0.03F) needle(p, cos(a) * h * d, y * d, sin(a) * h * d, cos(a) * h * (d + len), y * (d + len), sin(a) * h * (d + len), s * 0.03F * k, col[i % col.length]);
        }
    }
}
