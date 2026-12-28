package com.arcane.additions.anime;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.util.Mth;

import java.util.Random;

/** The remaining jutsu shapes. Local axes: +Z is forward, +Y is up, 0 is the feet (or the middle of a thrown thing). */
final class FxShapes {
    private FxShapes() {}

    private static final int WOOD = 0x8A5A30, LEAF = 0x3E8A30, STONE = 0x7A7268, DIRT = 0x6B4A2C, CLAY = 0xEDEAE0, WATER = 0x2E7BE8, INK = 0x111114;

    private static float rnd(Random r, float a) {
        return (r.nextFloat() - 0.5F) * 2 * a;
    }

    static void draw(FxRenderer g, FxEntity e, PoseStack ps, float age, float s, int c, float fade) {
        Random r = new Random(e.getId() * 7919L);
        float grow = Math.min(1F, age / 8F);
        switch (e.kind()) {
            // ---- basic ninjutsu
            case "smoke" -> {
                float d = Math.min(1F, age / 10F);
                for (int i = 0; i < 26; i++) {
                    ps.pushPose();
                    ps.translate(rnd(r, 0.9F) * d * s, r.nextFloat() * 1.9F * s, rnd(r, 0.9F) * d * s);
                    g.sphere(ps, (0.22F + r.nextFloat() * 0.3F) * s, i % 3 == 0 ? 0xD8D8D8 : 0xF2F2F2, Math.max(0F, 0.85F - age * 0.035F));
                    ps.popPose();
                }
            }
            case "log" -> { // Substitution: a log is left where the user was
                g.box(ps, -0.32F, 0.05F, -0.32F, 0.64F, 1.5F, 0.64F, WOOD, 1F);
                g.box(ps, -0.24F, 1.55F, -0.24F, 0.48F, 0.03F, 0.48F, 0xD8B078, 1F);
                g.box(ps, -0.1F, 1.585F, -0.1F, 0.2F, 0.01F, 0.2F, WOOD, 1F);
                g.beam(ps, 0.3F, 0.9F, 0, 0.6F, 1.2F, 0.1F, 0.07F, WOOD, 1F);
            }
            case "leaves" -> { // Body Flicker: a whirl of leaves
                for (int i = 0; i < 34; i++) {
                    float a = i * 1.1F + age * 0.55F, d = 0.45F + (i % 5) * 0.14F, y = (i * 0.075F + age * 0.06F) % 2.4F;
                    g.box(ps, Mth.cos(a) * d, y, Mth.sin(a) * d, 0.16F, 0.03F, 0.08F, i % 3 == 0 ? 0x7FB840 : LEAF, 0.95F * fade);
                }
            }
            case "ropes" -> {
                float fall = Math.min(0.9F, age * age * 0.006F);
                for (int k = 0; k < 4; k++) {
                    for (int i = 0; i < 7; i++) {
                        float a0 = i * 0.9F + k, a1 = a0 + 0.5F, y = Math.max(0.03F, 0.5F + k * 0.3F - fall * (1 + k * 0.4F)), d = 0.5F + fall;
                        if ((i + k) % 3 != 0) g.beam(ps, Mth.cos(a0) * d, y, Mth.sin(a0) * d, Mth.cos(a1) * d, y, Mth.sin(a1) * d, 0.04F, 0xC9A86A, 1F);
                    }
                }
            }
            case "pulse" -> { // a release: rings of chakra burst outward
                for (int i = 0; i < 3; i++) {
                    float t = ((age + i * 5) % 15) / 15F;
                    ps.pushPose();
                    ps.translate(0, 1, 0);
                    g.ring(ps, t * 2.5F * s, 0.07F, c, (1 - t) * fade);
                    ps.popPose();
                }
            }
            case "crows" -> {
                for (int i = 0; i < 18; i++) {
                    float a = i * 2.4F + age * (0.18F + (i % 3) * 0.05F), d = 0.5F + (i % 6) * 0.28F + age * 0.02F, y = 0.4F + (i % 9) * 0.26F;
                    float flap = Mth.sin(age * 1.1F + i) * 0.16F;
                    float x = Mth.cos(a) * d, z = Mth.sin(a) * d;
                    g.box(ps, x - 0.06F, y - 0.05F, z - 0.1F, 0.12F, 0.1F, 0.22F, INK, fade);
                    g.beam(ps, x, y, z, x + Mth.cos(a) * 0.3F, y + flap, z + Mth.sin(a) * 0.3F, 0.03F, INK, fade);
                    g.beam(ps, x, y, z, x - Mth.cos(a) * 0.3F, y + flap, z - Mth.sin(a) * 0.3F, 0.03F, INK, fade);
                }
            }
            case "hearts" -> {
                for (int i = 0; i < 16; i++) {
                    float t = (age * 0.03F + r.nextFloat()) % 1F;
                    ps.pushPose();
                    ps.translate(rnd(r, 1.6F), t * 2.6F, rnd(r, 1.6F));
                    g.sphereAt(ps, -0.08F, 0.05F, 0, 0.1F, 0xFF6FA8, 1 - t);
                    g.sphereAt(ps, 0.08F, 0.05F, 0, 0.1F, 0xFF6FA8, 1 - t);
                    g.beam(ps, 0, -0.17F, 0, 0, 0.02F, 0, 0.08F, 0xFF6FA8, 1 - t);
                    ps.popPose();
                }
            }
            // ---- Naruto's later forms
            case "sagemark" -> { // orange pigment around the eyes and natural energy gathering
                for (int sd = -1; sd <= 1; sd += 2) {
                    g.box(ps, sd * 0.13F - 0.08F, 1.68F, 0.27F, 0.16F, 0.05F, 0.02F, 0xF07A20, 1F);
                    g.box(ps, sd * 0.13F - 0.08F, 1.55F, 0.27F, 0.16F, 0.04F, 0.02F, 0xF07A20, 1F);
                }
                for (int i = 0; i < 22; i++) {
                    float t = (age * 0.025F + r.nextFloat()) % 1F, a = r.nextFloat() * Mth.TWO_PI, d = (1 - t) * 2.6F + 0.3F;
                    g.sphereAt(ps, Mth.cos(a) * d, r.nextFloat() * 2, Mth.sin(a) * d, 0.05F, 0xC8F080, t * fade);
                }
            }
            case "sixpaths" -> { // golden cloak, a collar of magatama and the black Truth-Seeking Balls behind
                g.flames(ps, age, 0.9F * s, 0xFFD84A, 0.4F * fade);
                for (int i = 0; i < 9; i++) {
                    float a = i * Mth.TWO_PI / 9;
                    g.sphereAt(ps, Mth.cos(a) * 1.15F, 1.5F + Mth.sin(a) * 1.0F + Mth.sin(age * 0.1F + i) * 0.05F, -0.6F, 0.17F, 0x07040A, 1F);
                }
                for (int i = 0; i < 6; i++) g.sphereAt(ps, Mth.cos(i * 1.05F) * 0.3F, 1.45F, Mth.sin(i * 1.05F) * 0.3F, 0.05F, 0x101010, 1F);
            }
            case "gudou" -> {
                g.sphere(ps, s * 0.6F, 0x07040A, 1F);
                g.sphere(ps, s * 0.75F, 0x3A2060, 0.25F);
            }
            case "chakraarm", "snakearm", "threads", "soul" -> { // something reaching from the user to the target (size = distance)
                ps.mulPose(Axis.XP.rotationDegrees(e.getXRot()));
                float len = Math.min(s, age * 2.2F);
                int n = Math.max(2, Mth.ceil(len * 2));
                int strands = e.kind().equals("threads") ? 5 : 1;
                for (int t = 0; t < strands; t++) {
                    float px = 0, py = 1.2F, pz = 0;
                    for (int k = 1; k <= n; k++) {
                        float z = len * k / n, w = k == n ? 0 : 1;
                        float x = Mth.sin(k * 0.8F - age * 0.5F + t * 1.9F) * 0.14F * w + (t - strands / 2) * 0.12F * w;
                        float y = 1.2F + Mth.cos(k * 0.6F - age * 0.4F + t) * 0.1F * w;
                        float rad = e.kind().equals("threads") ? 0.035F : e.kind().equals("soul") ? 0.05F : 0.13F;
                        int col = e.kind().equals("chakraarm") ? 0xFF8A14 : e.kind().equals("snakearm") ? 0xE8E6D8 : e.kind().equals("threads") ? INK : 0xBFE8FF;
                        g.beam(ps, px, py, pz, x, y, z, rad, col, e.kind().equals("soul") ? 0.55F : 0.95F);
                        px = x;
                        py = y;
                        pz = z;
                    }
                    if (e.kind().equals("chakraarm")) for (int f = -1; f <= 1; f++) g.beam(ps, px, py, pz, px + f * 0.28F, py + f * 0.1F, pz + 0.35F, 0.07F, 0xFF8A14, 0.95F);
                    if (e.kind().equals("snakearm")) {
                        g.box(ps, px - 0.18F, py - 0.12F, pz - 0.1F, 0.36F, 0.24F, 0.45F, 0xE8E6D8, 1F);
                        for (int f = -1; f <= 1; f += 2) g.box(ps, px + f * 0.1F - 0.04F, py + 0.12F, pz + 0.2F, 0.08F, 0.04F, 0.08F, 0xD0A000, 1F);
                    }
                    if (e.kind().equals("soul")) g.sphereAt(ps, px, py, pz, 0.3F, 0xDFF4FF, 0.55F);
                }
            }
            case "fists" -> { // a barrage from several directions
                for (int i = 0; i < 5; i++) {
                    float t = (age * 0.3F + i * 0.21F) % 1F, x = Mth.sin(i * 2.3F) * 0.8F, y = Mth.cos(i * 1.7F) * 0.6F;
                    g.box(ps, x - 0.17F, y - 0.15F, t * 0.9F - 0.4F, 0.34F, 0.3F, 0.32F, 0xE8B888, 0.9F);
                    g.box(ps, x - 0.14F, y - 0.12F, t * 0.9F - 0.75F, 0.28F, 0.24F, 0.36F, 0xF08020, 0.7F);
                }
            }
            case "frogfist" -> { // Frog Kumite: the unseen reach of natural energy around the fist
                g.sphere(ps, s * 0.5F, 0xC8F080, 0.35F);
                g.sphere(ps, s * 0.9F, 0xF0A040, 0.15F);
                for (int f = -1; f <= 1; f++) g.sphereAt(ps, f * s * 0.45F, s * 0.3F, s * 0.6F, s * 0.22F, 0x8AC040, 0.6F);
            }
            // ---- fire, lava, black flame
            case "fireball" -> {
                g.sphere(ps, s * 0.45F, 0xFFF0A0, 1F);
                g.sphere(ps, s * 0.75F, 0xFF8A10, 0.75F);
                g.sphere(ps, s * (0.98F + 0.06F * Mth.sin(age * 2)), 0xE83808, 0.35F);
                for (int i = 0; i < 18; i++) {
                    float t = (age * 0.11F + r.nextFloat()) % 1F;
                    g.sphereAt(ps, rnd(r, 0.6F) * s, rnd(r, 0.6F) * s + t * s * 0.4F, -s * (0.5F + t * 2.2F), s * 0.28F * (1 - t), t < 0.5F ? 0xFF9020 : 0xC02800, 0.8F * (1 - t));
                }
            }
            case "lava" -> {
                for (int i = 0; i < 9; i++) g.sphereAt(ps, rnd(r, 0.7F) * s, rnd(r, 0.5F) * s + Mth.sin(age * 0.6F + i) * 0.08F, -r.nextFloat() * 1.4F * s,
                        s * (0.25F + r.nextFloat() * 0.3F), i % 3 == 0 ? 0xFFB020 : i % 3 == 1 ? 0xD83800 : 0x501800, 0.95F);
            }
            case "blackspikes" -> { // Kagutsuchi: the black flame shaped into blades
                float h = grow * s;
                for (int i = 0; i < 16; i++) {
                    float a = i * Mth.TWO_PI / 16, d = i % 2 == 0 ? 2.2F : 3.4F;
                    g.beam(ps, Mth.cos(a) * d, 0, Mth.sin(a) * d, Mth.cos(a) * d * 1.15F, h * (1.4F + 0.4F * Mth.sin(age * 0.4F + i)), Mth.sin(a) * d * 1.15F, 0.13F, INK, 0.97F);
                }
            }
            // ---- earth
            case "earthspears" -> {
                for (int i = 0; i < 16; i++) {
                    float x = rnd(r, 1.8F), z = 1 + r.nextFloat() * 5, up = Mth.clamp(age / 5F - z * 0.15F, 0F, 1F);
                    for (int k = 0; k < 4; k++) g.box(ps, x - 0.22F + k * 0.05F, k * 0.55F * up - 0.1F, z - 0.22F + k * 0.05F, 0.44F - k * 0.1F, 0.55F * up, 0.44F - k * 0.1F, k % 2 == 0 ? STONE : DIRT, up > 0 ? 1F : 0F);
                }
            }
            case "earthwall" -> { // Earth-Style Wall with its row of dog heads
                float up = grow * 3;
                for (int i = -2; i <= 2; i++) {
                    g.box(ps, i * 1.02F - 0.5F, 0, 2.6F, 1.0F, up, 0.35F, i % 2 == 0 ? DIRT : 0x7A5836, 1F);
                    g.box(ps, i * 1.02F - 0.3F, up - 0.9F, 2.95F, 0.6F, 0.5F, 0.3F, STONE, grow);
                    for (int sd = -1; sd <= 1; sd += 2) g.box(ps, i * 1.02F + sd * 0.22F - 0.08F, up - 0.45F, 2.95F, 0.16F, 0.3F, 0.15F, STONE, grow);
                }
            }
            case "swamp" -> {
                g.disc(ps, 0, 0.05F, 0, s * grow, 0x3A2A18, 0.93F);
                for (int i = 0; i < 24; i++) {
                    float t = (age * 0.03F + r.nextFloat()) % 1F, a = r.nextFloat() * Mth.TWO_PI, d = Mth.sqrt(r.nextFloat()) * s * grow;
                    g.sphereAt(ps, Mth.cos(a) * d, 0.05F, Mth.sin(a) * d, 0.08F + t * 0.22F, 0x52391F, 1 - t);
                }
            }
            case "mound" -> { // Head Hunter: dragged into the ground up to the neck
                g.disc(ps, 0, 0.05F, 0, 1.2F, 0x3A2A18, 0.95F);
                for (int i = 0; i < 20; i++) {
                    float a = i * Mth.TWO_PI / 20, d = 0.55F + r.nextFloat() * 0.3F;
                    g.box(ps, Mth.cos(a) * d - 0.2F, 0, Mth.sin(a) * d - 0.2F, 0.4F, (0.3F + r.nextFloat() * 0.6F) * grow, 0.4F, i % 2 == 0 ? DIRT : 0x50381F, 1F);
                }
            }
            case "hounds" -> { // Fanged Pursuit: ninja hounds bite into the target from all sides
                for (int i = 0; i < 5; i++) {
                    ps.pushPose();
                    ps.mulPose(Axis.YP.rotationDegrees(i * 72));
                    float z = 0.55F + Math.max(0F, 1 - age / 5F) * 2;
                    int fur = i % 2 == 0 ? 0x8A6A48 : 0x5A5048;
                    g.box(ps, -0.22F, 0.25F, z + 0.35F, 0.44F, 0.4F, 0.75F, fur, 1F);
                    g.box(ps, -0.2F, 0.5F, z, 0.4F, 0.38F, 0.4F, fur, 1F);
                    g.box(ps, -0.12F, 0.5F, z - 0.2F, 0.24F, 0.16F, 0.22F, 0xD8C0A0, 1F);
                    for (int sd = -1; sd <= 1; sd += 2) {
                        g.box(ps, sd * 0.14F - 0.06F, 0.86F, z + 0.15F, 0.12F, 0.2F, 0.08F, fur, 1F);
                        g.box(ps, sd * 0.16F - 0.07F, 0, z + 0.45F, 0.14F, 0.28F, 0.14F, fur, 1F);
                    }
                    ps.popPose();
                }
            }
            case "rashomon" -> { // the great demon gate
                float up = grow * 4.5F, z = 3.0F;
                for (int sd = -1; sd <= 1; sd += 2) {
                    g.box(ps, sd * 2.3F - 0.45F, 0, z, 0.9F, up, 0.8F, 0x7A1C14, 1F);
                    g.box(ps, sd * 1.05F - 0.8F, 0, z + 0.2F, 1.6F, up * 0.85F, 0.35F, 0x4A2418, 1F);
                }
                g.box(ps, -3.2F, up, z - 0.15F, 6.4F, 0.6F, 1.1F, 0x2A2A30, grow);
                g.box(ps, -2.8F, up + 0.6F, z, 5.6F, 0.45F, 0.8F, 0x7A1C14, grow);
                g.box(ps, -0.9F, up * 0.45F, z - 0.25F, 1.8F, 1.3F, 0.3F, 0xB89870, grow); // demon face
                for (int sd = -1; sd <= 1; sd += 2) {
                    g.box(ps, sd * 0.45F - 0.22F, up * 0.45F + 0.75F, z - 0.3F, 0.44F, 0.2F, 0.06F, 0xFFE040, grow);
                    g.beam(ps, sd * 0.6F, up * 0.45F + 1.25F, z - 0.2F, sd * 1.3F, up * 0.45F + 2.1F, z - 0.3F, 0.11F, 0xE8E0C8, grow);
                    g.box(ps, sd * 0.35F - 0.08F, up * 0.45F + 0.05F, z - 0.3F, 0.16F, 0.35F, 0.05F, 0xF8F4E8, grow);
                }
            }
            // ---- water
            case "waterfall" -> { // a huge mass of water rolling forward
                for (int i = -4; i <= 4; i++) {
                    float h = (2.6F - Math.abs(i) * 0.2F + Mth.sin(age * 0.6F + i) * 0.25F) * s * 0.6F;
                    g.box(ps, i * 0.55F * s - 0.3F * s, -s, -0.2F, 0.6F * s, h, 0.8F * s, WATER, 0.6F);
                    g.sphereAt(ps, i * 0.55F * s, h - s, 0.4F * s, 0.4F * s, 0xEAF6FF, 0.8F);
                    g.box(ps, i * 0.55F * s - 0.25F * s, -s, -1.8F * s, 0.5F * s, h * 0.55F, 1.6F * s, WATER, 0.4F);
                }
            }
            case "waterprison" -> {
                g.sphere(ps, 1.45F * s, 0x4A9AF0, 0.38F);
                g.sphere(ps, 1.55F * s, 0xBFE4FF, 0.14F);
                for (int i = 0; i < 18; i++) {
                    float t = (age * 0.025F + r.nextFloat()) % 1F;
                    g.sphereAt(ps, rnd(r, 0.9F), t * 2.4F - 1.2F, rnd(r, 0.9F), 0.06F, 0xEAF6FF, 0.9F);
                }
            }
            case "flood" -> {
                float rr = s * Math.min(1F, age / 14F);
                g.disc(ps, 0, 0.3F, 0, rr, WATER, 0.55F);
                for (int i = 0; i < 40; i++) {
                    float a = i * Mth.TWO_PI / 40;
                    g.sphereAt(ps, Mth.cos(a) * rr, 0.5F + Mth.sin(age * 0.7F + i) * 0.35F, Mth.sin(a) * rr, 0.55F, i % 2 == 0 ? 0xEAF6FF : WATER, 0.7F);
                }
            }
            case "shark" -> { // Water Shark Bomb
                g.sphereAt(ps, 0, 0, 0, 0.55F * s, WATER, 0.85F);
                g.beam(ps, 0, 0, 0, 0, 0, -1.8F * s, 0.3F * s, WATER, 0.8F);
                g.box(ps, -0.4F * s, -0.05F * s, 0.2F * s, 0.8F * s, 0.45F * s, 0.75F * s, WATER, 0.9F);
                g.box(ps, -0.35F * s, -0.5F * s, 0.25F * s, 0.7F * s, 0.18F * s, 0.65F * s, WATER, 0.9F);
                for (int k = 0; k < 5; k++) for (int sd = -1; sd <= 1; sd += 2) {
                    g.box(ps, sd * 0.3F * s - 0.04F * s, -0.2F * s, (0.35F + k * 0.12F) * s, 0.08F * s, 0.15F * s, 0.06F * s, 0xFFFFFF, 1F);
                }
                g.beam(ps, 0, 0.3F * s, -0.3F * s, 0, 1.2F * s, -0.9F * s, 0.1F * s, 0x1C5AB8, 0.95F);
                for (int sd = -1; sd <= 1; sd += 2) {
                    g.beam(ps, sd * 0.4F * s, -0.1F * s, 0, sd * 1.2F * s, -0.45F * s, -0.6F * s, 0.08F * s, 0x1C5AB8, 0.95F);
                    g.sphereAt(ps, sd * 0.34F * s, 0.25F * s, 0.85F * s, 0.08F * s, 0xFF3030, 1F);
                    g.beam(ps, 0, 0, -1.8F * s, 0, sd * 0.7F * s, -2.5F * s, 0.09F * s, 0x1C5AB8, 0.95F);
                }
            }
            // ---- wind
            case "gust" -> {
                for (int i = 0; i < 46; i++) {
                    float t = (age * 0.09F + r.nextFloat()) % 1F, a = r.nextFloat() * Mth.TWO_PI + age * 0.3F, d = 0.2F + t * 2.6F;
                    float z = t * 9F;
                    g.beam(ps, Mth.cos(a) * d, 1 + Mth.sin(a) * d * 0.6F, z, Mth.cos(a + 0.35F) * d, 1 + Mth.sin(a + 0.35F) * d * 0.6F, z + 0.6F, 0.035F, 0xE8FFF4, 0.8F * (1 - t));
                }
            }
            case "windpress" -> {
                for (int i = 0; i < 5; i++) {
                    float t = (age * 0.08F + i * 0.2F) % 1F;
                    ps.pushPose();
                    ps.translate(0, 6 * (1 - t), 0);
                    g.ring(ps, s * (0.45F + t * 0.55F), 0.12F, 0xE8FFF4, 0.35F + t * 0.45F);
                    ps.popPose();
                }
            }
            case "crescent" -> {
                for (int i = -8; i < 8; i++) {
                    float a0 = i * 0.17F, a1 = (i + 1) * 0.17F;
                    float w = 0.14F * s * (1 - Math.abs(i + 0.5F) / 9F);
                    g.beam(ps, Mth.sin(a0) * s * 1.4F, 0, Mth.cos(a0) * s * 1.4F - s, Mth.sin(a1) * s * 1.4F, 0, Mth.cos(a1) * s * 1.4F - s, Math.max(0.02F, w), 0xEFFFF8, 0.85F);
                }
            }
            // ---- body arts and clans
            case "veins" -> { // Byakugan: raised veins at the temples, pale eyes
                for (int sd = -1; sd <= 1; sd += 2) {
                    g.box(ps, sd * 0.12F - 0.07F, 1.64F, 0.27F, 0.14F, 0.08F, 0.02F, 0xEDEAFF, 1F);
                    for (int k = 0; k < 3; k++) g.beam(ps, sd * 0.2F, 1.68F, 0.26F, sd * (0.34F + k * 0.03F), 1.8F - k * 0.13F, 0.2F, 0.012F, 0x7A6AA8, 1F);
                }
                float t = (age % 30) / 30F;
                ps.pushPose();
                ps.translate(0, 0.1, 0);
                g.ring(ps, t * 12, 0.05F, 0xDDE8FF, (1 - t) * 0.6F);
                ps.popPose();
            }
            case "palmhit" -> { // Gentle Fist: chakra needles driven into the tenketsu
                for (int i = 0; i < 14; i++) {
                    float x = rnd(r, 0.3F), y = 0.3F + r.nextFloat() * 1.4F;
                    g.sphereAt(ps, x, y, 0.33F, 0.05F, 0x70E0FF, 1F);
                    g.beam(ps, x, y, 0.35F, x * 1.6F, y, 0.9F, 0.012F, 0xBFEFFF, Math.max(0F, 1 - age * 0.06F));
                }
            }
            case "kickarc" -> { // Leaf Whirlwind
                ps.translate(0, 0.9, 0);
                for (int i = 0; i < 22; i++) {
                    float a0 = age * 0.9F - i * 0.2F, a1 = a0 - 0.2F, d = 1.7F * s;
                    g.beam(ps, Mth.cos(a0) * d, i * 0.012F, Mth.sin(a0) * d, Mth.cos(a1) * d, (i + 1) * 0.012F, Mth.sin(a1) * d, 0.16F * (1 - i / 24F), 0xD8F0D0, (1 - i / 22F) * fade);
                }
            }
            case "drunk" -> {
                for (int i = 0; i < 12; i++) {
                    float t = (age * 0.025F + r.nextFloat()) % 1F;
                    g.sphereAt(ps, rnd(r, 0.7F) + Mth.sin(age * 0.2F + i) * 0.2F, 1 + t * 1.6F, rnd(r, 0.7F), 0.05F + t * 0.08F, 0xFFB8C8, 0.7F * (1 - t));
                }
            }
            case "meatball" -> { // Human Boulder: a huge rolling ball
                ps.translate(0, 0.4, 0);
                ps.mulPose(Axis.XP.rotationDegrees(age * 40));
                g.sphere(ps, 1.5F * s, 0xC83828, fade);
                g.ring(ps, 1.52F * s, 0.14F, 0xE8D8B0, fade);
                for (int i = 0; i < 14; i++) {
                    ps.pushPose();
                    ps.mulPose(Axis.YP.rotationDegrees(i * 137));
                    ps.mulPose(Axis.XP.rotationDegrees(i * 67));
                    g.beam(ps, 0, 1.4F * s, 0, 0, 1.9F * s, 0, 0.07F, 0x8A3A18, fade);
                    ps.popPose();
                }
            }
            case "drill" -> { // Fang over Fang: a spinning drill
                ps.translate(0, 0.2, 0);
                ps.mulPose(Axis.ZP.rotationDegrees(age * 70));
                for (int i = 0; i < 40; i++) {
                    float t = i / 40F, a = t * 18F, d = (1 - t) * 1.1F * s;
                    float a2 = (i + 1) / 40F * 18F, d2 = (1 - (i + 1) / 40F) * 1.1F * s;
                    g.beam(ps, Mth.cos(a) * d, Mth.sin(a) * d, t * 2.2F - 1, Mth.cos(a2) * d2, Mth.sin(a2) * d2, (i + 1) / 40F * 2.2F - 1, 0.09F, i % 2 == 0 ? 0xD8D0C0 : 0x8A7A68, 0.85F);
                }
            }
            case "bigarms" -> { // Expansion: giant arms
                for (int sd = -1; sd <= 1; sd += 2) {
                    g.beam(ps, sd * 0.4F, 1.3F, 0, sd * 1.5F, 1.2F, 0.3F, 0.28F * s, 0xE8B888, fade);
                    g.box(ps, sd * 1.8F - 0.55F * s, 0.7F, 0, 1.1F * s, 1.0F * s, 1.1F * s, 0xE8B888, fade);
                }
                g.sphereAt(ps, 0, 1.0F, 0, 0.9F * s, 0xC83828, 0.45F * fade);
            }
            case "bugs" -> {
                for (int i = 0; i < 80; i++) {
                    float a = r.nextFloat() * Mth.TWO_PI + age * (0.1F + r.nextFloat() * 0.3F) * (i % 2 == 0 ? 1 : -1), d = 0.35F + r.nextFloat() * 0.55F;
                    float y = r.nextFloat() * 2.1F + Mth.sin(age * 0.4F + i) * 0.1F;
                    g.box(ps, Mth.cos(a) * d, y, Mth.sin(a) * d, 0.07F, 0.05F, 0.09F, INK, 1F);
                }
            }
            case "crater" -> { // monstrous strength: the ground splits
                float rr = Math.min(1F, age / 5F) * 3 * s;
                for (int i = 0; i < 11; i++) {
                    float a = i * Mth.TWO_PI / 11 + rnd(r, 0.2F);
                    g.beam(ps, 0, -0.8F, 0, Mth.cos(a) * rr, -0.9F, Mth.sin(a) * rr, 0.06F, INK, 0.95F);
                    g.box(ps, Mth.cos(a) * rr * 0.6F - 0.18F, -1.0F + Math.max(0F, age * 0.18F - age * age * 0.012F), Mth.sin(a) * rr * 0.6F - 0.18F, 0.36F, 0.3F, 0.36F, i % 2 == 0 ? STONE : DIRT, 1F);
                }
                g.sphere(ps, 0.6F * s, 0xFF9AB8, Math.max(0F, 0.7F - age * 0.08F));
            }
            case "seal" -> { // Strength of a Hundred: the diamond seal and its marks spread over the skin
                g.box(ps, -0.05F, 1.82F, 0.27F, 0.1F, 0.1F, 0.02F, 0x7A40C8, 1F);
                float up = Math.min(1F, age / 15F);
                for (int sd = -1; sd <= 1; sd += 2) {
                    g.beam(ps, sd * 0.05F, 1.82F, 0.28F, sd * 0.2F, 1.82F - 0.45F * up, 0.28F, 0.015F, 0x201030, 1F);
                    g.beam(ps, sd * 0.3F, 1.3F, 0.16F, sd * 0.4F, 1.3F - 0.6F * up, 0.16F, 0.018F, 0x201030, 1F);
                }
                g.steam(ps, r, age, 0.9F, 0xF4F0EC, 0.35F * fade, 18);
            }
            case "healglow" -> { // Mystical Palm: green chakra over the wound
                for (int sd = -1; sd <= 1; sd += 2) {
                    g.sphereAt(ps, sd * 0.22F, 1.0F, 0.55F, 0.16F, 0x60F090, 0.8F);
                    g.sphereAt(ps, sd * 0.22F, 1.0F, 0.55F, 0.28F, 0x60F090, 0.3F * fade);
                }
                for (int i = 0; i < 14; i++) {
                    float t = (age * 0.03F + r.nextFloat()) % 1F;
                    g.sphereAt(ps, rnd(r, 0.6F), t * 2, rnd(r, 0.6F), 0.05F, 0x90FFB0, (1 - t) * fade);
                }
            }
            case "toadmouth" -> { // Toad-Mouth Bind: the inside of a toad's stomach closes around the area
                for (int i = 0; i < 20; i++) {
                    float a = i * Mth.TWO_PI / 20, h = (2.2F + Mth.sin(age * 0.2F + i * 2) * 0.35F) * grow;
                    g.beam(ps, Mth.cos(a) * s, 0, Mth.sin(a) * s, Mth.cos(a) * s * 0.85F, h, Mth.sin(a) * s * 0.85F, 0.55F, i % 2 == 0 ? 0xD86070 : 0xB84858, 0.8F);
                }
                g.disc(ps, 0, 0.05F, 0, s * grow, 0xC85868, 0.7F);
            }
            case "hairneedles" -> { // Needle Jizo: the white hair becomes a shell of needles
                for (int i = 0; i < 90; i++) {
                    float y = r.nextFloat() * 2F - 0.6F, a = r.nextFloat() * Mth.TWO_PI, h = Mth.sqrt(Math.max(0F, 1 - y * y / 2));
                    float len = 1.5F * grow;
                    g.beam(ps, Mth.cos(a) * h * 0.5F, 1 + y * 0.5F, Mth.sin(a) * h * 0.5F, Mth.cos(a) * h * len, 1 + y * len * 0.8F, Mth.sin(a) * h * len, 0.022F, 0xF2F2F4, fade);
                }
            }
            case "snake" -> {
                float px = 0, py = 0, pz = 0;
                for (int k = 1; k <= 12; k++) {
                    float nx = Mth.sin(k * 0.8F - age * 0.9F) * 0.35F * s, nz = -k * 0.3F * s;
                    g.beam(ps, px, py, pz, nx, 0, nz, 0.17F * s * (1 - k / 16F), k % 2 == 0 ? 0x8A8A50 : 0x6A6A38, 1F);
                    px = nx;
                    pz = nz;
                }
                g.box(ps, -0.24F * s, -0.14F * s, -0.1F, 0.48F * s, 0.28F * s, 0.55F * s, 0x8A8A50, 1F);
                for (int sd = -1; sd <= 1; sd += 2) g.box(ps, sd * 0.14F * s - 0.05F * s, 0.14F * s, 0.25F * s, 0.1F * s, 0.05F * s, 0.1F * s, 0xF0C000, 1F);
                g.beam(ps, 0, -0.05F, 0.5F * s, 0, -0.1F, 0.95F * s, 0.02F, 0xD02040, 1F);
            }
            case "coffins" -> { // Impure World Reincarnation: coffins rise out of the ground
                float up = Math.min(1F, age / 20F);
                for (int i = -1; i <= 1; i++) {
                    float x = i * 1.6F, y = (up - 1) * 2.4F;
                    g.box(ps, x - 0.5F, y, 2.4F, 1.0F, 2.3F, 0.55F, 0x6A4A28, 1F);
                    g.box(ps, x - 0.38F, y + 0.15F, 2.35F, 0.76F, 2.0F, 0.06F, 0x4A3018, 1F);
                    g.box(ps, x - 0.06F, y + 1.0F, 2.3F, 0.12F, 0.9F, 0.06F, 0xC8B080, 1F);
                    g.box(ps, x - 0.3F, y + 1.55F, 2.3F, 0.6F, 0.12F, 0.06F, 0xC8B080, 1F);
                }
            }
            case "forest" -> { // Deep Forest Emergence
                for (int i = 0; i < 24; i++) {
                    float a = r.nextFloat() * Mth.TWO_PI, d = 1.8F + r.nextFloat() * s, up = Mth.clamp(age / 16F - d * 0.04F, 0F, 1F);
                    float x = Mth.cos(a) * d, z = Mth.sin(a) * d, h = (2.5F + r.nextFloat() * 3) * up;
                    g.beam(ps, x, 0, z, x + rnd(r, 0.8F), h, z + rnd(r, 0.8F), 0.28F, WOOD, 1F);
                    g.sphereAt(ps, x, h + 0.2F, z, 0.95F * up, i % 2 == 0 ? LEAF : 0x2E6A24, 0.9F);
                }
            }
            case "flowertree" -> { // a world of giant flowering trees
                float up = Math.min(1F, age / 16F);
                for (int i = 0; i < 10; i++) {
                    float a = i * Mth.TWO_PI / 10, d = s * (i % 2 == 0 ? 0.55F : 1F);
                    float x = Mth.cos(a) * d, z = Mth.sin(a) * d, h = 4.5F * up;
                    g.beam(ps, x, 0, z, x * 0.8F, h, z * 0.8F, 0.35F, WOOD, 1F);
                    for (int p = 0; p < 5; p++) {
                        float pa = p * Mth.TWO_PI / 5 + age * 0.02F;
                        g.sphereAt(ps, x * 0.8F + Mth.cos(pa) * 0.6F * up, h + 0.2F, z * 0.8F + Mth.sin(pa) * 0.6F * up, 0.45F * up, 0xF890B8, 0.95F);
                    }
                    g.sphereAt(ps, x * 0.8F, h + 0.35F, z * 0.8F, 0.3F * up, 0xFFE060, 1F);
                }
            }
            case "woodprison" -> { // Four-Pillar Prison
                float up = grow * 2.6F;
                for (int i = 0; i <= 3; i++) {
                    float t = -1.2F + i * 0.8F;
                    for (int sd = -1; sd <= 1; sd += 2) {
                        g.box(ps, t - 0.09F, 0, sd * 1.2F - 0.09F, 0.18F, up, 0.18F, WOOD, 1F);
                        g.box(ps, sd * 1.2F - 0.09F, 0, t - 0.09F, 0.18F, up, 0.18F, WOOD, 1F);
                    }
                }
                g.box(ps, -1.45F, up, -1.45F, 2.9F, 0.25F, 2.9F, 0x6A4422, grow);
            }
            // ---- the Six Paths of Pain and the Akatsuki
            case "absorbdome" -> { // Preta Path: a barrier that drinks ninjutsu
                g.sphereAt(ps, 0, 1, 0, 1.7F, 0x9A50E0, 0.22F * fade);
                for (int i = 0; i < 26; i++) {
                    float t = (age * 0.06F + r.nextFloat()) % 1F, a = r.nextFloat() * Mth.TWO_PI, y = rnd(r, 1F), d = 2.6F * (1 - t) + 0.2F;
                    g.sphereAt(ps, Mth.cos(a) * d, 1 + y * d * 0.5F, Mth.sin(a) * d, 0.07F, 0xD0A0FF, t * fade);
                }
            }
            case "enma" -> { // Naraka Path: the King of Hell's head looms behind the target
                float y = 0.4F + grow * 1.6F, z = -2.0F;
                g.box(ps, -1.4F, y, z, 2.8F, 2.6F, 1.2F, 0x5A2A78, 0.9F);
                g.box(ps, -1.0F, y + 2.6F, z + 0.1F, 2.0F, 0.6F, 1.0F, 0x2A1038, 0.9F);
                g.box(ps, -1.1F, y + 0.25F, z + 1.2F, 2.2F, 0.7F, 0.1F, 0x100008, 1F);
                for (int i = -4; i <= 4; i++) g.box(ps, i * 0.23F - 0.06F, y + 0.7F, z + 1.3F, 0.12F, 0.25F, 0.04F, 0xF8F0E0, 1F);
                for (int sd = -1; sd <= 1; sd += 2) {
                    g.box(ps, sd * 0.65F - 0.33F, y + 1.6F, z + 1.2F, 0.66F, 0.4F, 0.08F, 0xFFD030, 1F);
                    g.box(ps, sd * 0.65F - 0.09F, y + 1.68F, z + 1.28F, 0.18F, 0.24F, 0.03F, INK, 1F);
                    g.beam(ps, sd * 0.9F, y + 2.9F, z + 0.6F, sd * 2.0F, y + 4.0F, z + 0.5F, 0.2F, 0xE8E0C8, 1F);
                }
            }
            case "missile" -> { // Asura Path
                g.beam(ps, 0, 0, -0.5F * s, 0, 0, 0.4F * s, 0.16F * s, 0x9098A0, 1F);
                g.beam(ps, 0, 0, 0.4F * s, 0, 0, 0.7F * s, 0.09F * s, 0xC82020, 1F);
                for (int i = 0; i < 4; i++) g.beam(ps, 0, 0, -0.3F * s, Mth.cos(i * Mth.HALF_PI) * 0.35F * s, Mth.sin(i * Mth.HALF_PI) * 0.35F * s, -0.65F * s, 0.04F * s, 0x505860, 1F);
                for (int i = 1; i <= 6; i++) g.sphereAt(ps, rnd(r, 0.1F), rnd(r, 0.1F), -0.6F * s - i * 0.3F * s, (0.08F + i * 0.035F) * s, i < 3 ? 0xFFA030 : 0xB0B0B0, 0.9F - i * 0.12F);
            }
            case "asura" -> { // three faces and six arms
                for (int sd = -1; sd <= 1; sd += 2) {
                    g.box(ps, sd * 0.42F - 0.2F, 1.5F, -0.2F, 0.4F, 0.45F, 0.4F, 0xB8B8B0, fade);
                    for (int k = 0; k < 3; k++) {
                        float y = 1.35F - k * 0.22F + Mth.sin(age * 0.15F + k) * 0.05F;
                        g.beam(ps, sd * 0.25F, 1.25F, -0.15F, sd * (1.1F + k * 0.1F), y + (1 - k) * 0.45F, 0.25F, 0.08F, 0x9098A0, fade);
                        g.box(ps, sd * (1.1F + k * 0.1F) - 0.1F, y + (1 - k) * 0.45F - 0.1F, 0.2F, 0.2F, 0.2F, 0.25F, 0x606870, fade);
                    }
                }
            }
            case "beasts" -> { // Animal Path: the great summons with ripple eyes and black rods
                for (int sd = -1; sd <= 1; sd += 2) {
                    float x = sd * 3.2F, up = grow;
                    g.box(ps, x - 1.0F, 0, 0.2F, 2.0F, 1.7F * up, 2.2F, sd < 0 ? 0x6A4A30 : 0x8A3A30, 1F);
                    g.box(ps, x - 0.7F, 1.6F * up, 2.0F, 1.4F, 1.2F * up, 1.1F, sd < 0 ? 0x6A4A30 : 0x8A3A30, 1F);
                    for (int i = -1; i <= 1; i += 2) {
                        g.box(ps, x + i * 0.4F - 0.2F, 2.2F * up, 3.1F, 0.4F, 0.3F, 0.05F, 0xB090E0, up);
                        g.box(ps, x + i * 0.4F - 0.05F, 2.3F * up, 3.14F, 0.1F, 0.1F, 0.03F, INK, up);
                        g.beam(ps, x + i * 0.45F, 2.7F * up, 2.5F, x + i * 0.9F, 3.7F * up, 2.4F, 0.1F, 0xE8E0C8, up);
                    }
                    for (int k = 0; k < 3; k++) g.beam(ps, x - 0.4F + k * 0.4F, 1.7F * up, 1.0F, x - 0.6F + k * 0.6F, 2.5F * up, 0.6F, 0.05F, INK, up);
                }
            }
            case "claybird", "claybig" -> { // exploding clay
                if (e.kind().equals("claybird")) {
                    float flap = Mth.sin(age * 1.2F) * 0.35F * s;
                    g.sphere(ps, 0.28F * s, CLAY, 1F);
                    g.sphereAt(ps, 0, 0.18F * s, 0.32F * s, 0.17F * s, CLAY, 1F);
                    g.beam(ps, 0, 0.18F * s, 0.45F * s, 0, 0.14F * s, 0.7F * s, 0.045F * s, 0xC8C0A8, 1F);
                    for (int sd = -1; sd <= 1; sd += 2) {
                        g.beam(ps, 0, 0, 0, sd * 1.0F * s, flap, -0.25F * s, 0.07F * s, CLAY, 1F);
                        g.sphereAt(ps, sd * 0.09F * s, 0.24F * s, 0.45F * s, 0.035F * s, INK, 1F);
                    }
                } else { // the giant clay doll
                    g.sphere(ps, 0.7F * s, CLAY, 1F);
                    g.sphereAt(ps, 0, 0.85F * s, 0, 0.45F * s, CLAY, 1F);
                    for (int sd = -1; sd <= 1; sd += 2) {
                        g.beam(ps, sd * 0.5F * s, 0.1F * s, 0, sd * 1.4F * s, 0.5F * s, 0, 0.2F * s, CLAY, 1F);
                        g.box(ps, sd * 0.17F * s - 0.08F * s, 0.9F * s, 0.43F * s, 0.16F * s, 0.08F * s, 0.03F * s, INK, 1F);
                    }
                }
            }
            case "clayman" -> { // C4 Karura: a huge likeness that bursts into a cloud too fine to see
                float up = Math.min(1F, age / 20F);
                float k = 2.4F * up;
                if (up > 0) {
                    for (int sd = -1; sd <= 1; sd += 2) {
                        g.box(ps, sd * 0.35F * k - 0.22F * k, 0, 1.5F, 0.44F * k, 1.1F * k, 0.44F * k, CLAY, 0.95F);
                        g.beam(ps, sd * 0.55F * k, 2.0F * k, 1.5F + 0.2F * k, sd * 1.3F * k, 1.4F * k, 1.5F + 0.4F * k, 0.16F * k, CLAY, 0.95F);
                    }
                    g.box(ps, -0.6F * k, 1.1F * k, 1.5F, 1.2F * k, 1.1F * k, 0.55F * k, CLAY, 0.95F);
                    g.box(ps, -0.42F * k, 2.2F * k, 1.5F, 0.84F * k, 0.8F * k, 0.7F * k, CLAY, 0.95F);
                    g.box(ps, 0.02F * k, 2.55F * k, 1.5F + 0.7F * k, 0.4F * k, 0.14F * k, 0.02F, INK, 1F);
                }
            }
            case "suckin" -> { // Self-Destruct: everything collapses into the chest before the blast
                float t = Math.min(1F, age / 30F);
                g.sphereAt(ps, 0, 1.1F, 0, 0.15F + t * 0.75F, CLAY, 0.95F);
                for (int i = 0; i < 40; i++) {
                    float u = (age * 0.07F + r.nextFloat()) % 1F, a = r.nextFloat() * Mth.TWO_PI, y = rnd(r, 1F), d = 4 * (1 - u);
                    g.sphereAt(ps, Mth.cos(a) * d, 1.1F + y * d * 0.5F, Mth.sin(a) * d, 0.08F, i % 2 == 0 ? CLAY : 0x282020, u);
                }
            }
            case "jashin" -> { // the Jashin mark: a circle holding an inverted triangle
                ps.translate(0, 0.07, 0);
                g.ring(ps, 1.6F, 0.07F, 0xA80810, 0.97F);
                for (int i = 0; i < 3; i++) {
                    float a0 = i * Mth.TWO_PI / 3 - Mth.HALF_PI, a1 = (i + 1) * Mth.TWO_PI / 3 - Mth.HALF_PI;
                    g.beam(ps, Mth.cos(a0) * 1.55F, 0, Mth.sin(a0) * 1.55F, Mth.cos(a1) * 1.55F, 0, Mth.sin(a1) * 1.55F, 0.05F, 0xA80810, 0.97F);
                }
                g.beam(ps, -0.2F, 1.4F, 0.6F, 0.2F, 0.7F, 0.15F, 0.035F, 0x303038, 1F);
            }
            case "needle" -> {
                for (int i = 0; i < 5; i++) {
                    float x = rnd(r, 0.3F), y = rnd(r, 0.3F);
                    g.beam(ps, x, y, -0.25F, x, y, 0.3F, 0.016F, 0xD8E0E8, 1F);
                }
            }
            case "swirlpaper" -> {
                for (int i = 0; i < 30; i++) {
                    float a = i * 1.3F + age * 0.3F, d = 0.6F + (i % 4) * 0.2F, y = (i * 0.08F + age * 0.04F) % 2.4F;
                    g.box(ps, Mth.cos(a) * d, y, Mth.sin(a) * d, 0.2F, 0.2F, 0.02F, 0xF4F4F8, 0.95F * fade);
                }
            }
            case "icemirrors" -> { // Demonic Ice Mirrors surround the target
                float up = grow;
                for (int i = 0; i < 12; i++) {
                    ps.pushPose();
                    ps.mulPose(Axis.YP.rotationDegrees(i * 30));
                    float y = i % 2 == 0 ? 0 : 2.3F, z = i % 2 == 0 ? 3.4F : 3.0F;
                    g.box(ps, -0.6F, y, z, 1.2F, 2.1F * up, 0.08F, 0xBFEFFF, 0.55F);
                    g.box(ps, -0.66F, y - 0.05F, z + 0.05F, 1.32F, 0.08F, 0.06F, 0xEFFFFF, up);
                    g.box(ps, -0.66F, y + 2.1F * up, z + 0.05F, 1.32F, 0.08F, 0.06F, 0xEFFFFF, up);
                    ps.popPose();
                }
            }
            case "mist" -> {
                for (int i = 0; i < 46; i++) {
                    float a = r.nextFloat() * Mth.TWO_PI + age * 0.006F, d = 1.2F + Mth.sqrt(r.nextFloat()) * s;
                    g.sphereAt(ps, Mth.cos(a) * d * grow, 0.4F + r.nextFloat() * 1.8F, Mth.sin(a) * d * grow, 0.8F + r.nextFloat() * 0.9F, 0xDCE6EC, 0.3F * fade);
                }
            }
            case "cube" -> { // Dust Release: a transparent cube that takes apart what is inside
                float k = s * (0.7F + 0.3F * grow);
                g.box(ps, -k, -k, -k, k * 2, k * 2, k * 2, 0xF0F4FF, 0.18F);
                for (int sa = -1; sa <= 1; sa += 2) for (int sb = -1; sb <= 1; sb += 2) {
                    g.beam(ps, -k, sa * k, sb * k, k, sa * k, sb * k, 0.04F, 0xFFFFFF, 0.95F);
                    g.beam(ps, sa * k, -k, sb * k, sa * k, k, sb * k, 0.04F, 0xFFFFFF, 0.95F);
                    g.beam(ps, sa * k, sb * k, -k, sa * k, sb * k, k, 0.04F, 0xFFFFFF, 0.95F);
                }
                g.sphere(ps, k * 0.3F, 0xFFFFFF, 0.7F);
            }
            case "inkbeast" -> { // Super Beast Imitating Drawing: a lion drawn in ink
                float run = Mth.sin(age * 1.1F) * 0.25F;
                g.box(ps, -0.4F * s, -0.25F * s, -0.9F * s, 0.8F * s, 0.7F * s, 1.4F * s, INK, 0.92F);
                g.box(ps, -0.34F * s, 0.15F * s, 0.45F * s, 0.68F * s, 0.65F * s, 0.55F * s, INK, 0.95F);
                for (int i = 0; i < 9; i++) g.beam(ps, 0, 0.45F * s, 0.45F * s, Mth.cos(i * 0.7F) * 0.75F * s, (0.45F + Mth.sin(i * 0.7F) * 0.75F) * s, 0.15F * s, 0.07F * s, 0x303038, 0.9F);
                for (int sd = -1; sd <= 1; sd += 2) {
                    g.box(ps, sd * 0.17F * s - 0.07F * s, 0.5F * s, 1.0F * s, 0.14F * s, 0.08F * s, 0.02F * s, 0xFFFFFF, 1F);
                    g.beam(ps, sd * 0.3F * s, -0.2F * s, 0.35F * s, sd * 0.3F * s, -0.8F * s, (0.35F + run) * s, 0.1F * s, INK, 0.92F);
                    g.beam(ps, sd * 0.3F * s, -0.2F * s, -0.7F * s, sd * 0.3F * s, -0.8F * s, (-0.7F - run) * s, 0.1F * s, INK, 0.92F);
                }
            }
            case "kamui" -> { // space twisting into one point
                ps.translate(0, 1.3, 0.3);
                for (int i = 0; i < 60; i++) {
                    float t = i / 60F, a = t * 16F - age * 0.6F, d = t * 1.6F * s;
                    float t2 = (i + 1) / 60F, a2 = t2 * 16F - age * 0.6F, d2 = t2 * 1.6F * s;
                    g.beam(ps, Mth.cos(a) * d, Mth.sin(a) * d, t * 0.3F, Mth.cos(a2) * d2, Mth.sin(a2) * d2, t2 * 0.3F, 0.02F + t * 0.04F, i % 2 == 0 ? INK : 0x5A3A78, 0.95F * fade);
                }
            }
            case "swapmark" -> { // the Rinnegan's ripples
                ps.translate(0, 1.2, 0);
                ps.mulPose(Axis.XP.rotationDegrees(90));
                for (int i = 1; i <= 4; i++) g.ring(ps, i * 0.3F, 0.025F, 0xB090F0, (1 - age / 30F) * fade);
                g.disc(ps, 0, 0, 0, 0.09F, INK, 1F);
            }
            case "pullin" -> { // Universal Pull
                for (int i = 0; i < 28; i++) {
                    float t = (age * 0.12F + r.nextFloat()) % 1F, a = r.nextFloat() * Mth.TWO_PI, y = rnd(r, 1F), d = 2.2F * (1 - t);
                    g.beam(ps, Mth.cos(a) * d, 1 + y * d * 0.6F, Mth.sin(a) * d, Mth.cos(a) * d * 0.7F, 1 + y * d * 0.42F, Mth.sin(a) * d * 0.7F, 0.025F, 0xD0C0F0, t);
                }
            }
            case "joueye" -> { // the pale blue Jogan
                ps.translate(0.13, 1.66, 0.3);
                ps.mulPose(Axis.XP.rotationDegrees(90));
                g.disc(ps, 0, 0, 0, 0.11F, 0x70D8FF, 1F);
                g.ring(ps, 0.11F, 0.015F, 0xFFFFFF, 1F);
                g.disc(ps, 0, 0.005F, 0, 0.04F, 0x103050, 1F);
                for (int i = 0; i < 8; i++) g.beam(ps, 0, 0, 0, Mth.cos(i * 0.785F) * 0.35F, 0, Mth.sin(i * 0.785F) * 0.35F, 0.006F, 0xBFEFFF, 0.6F);
            }
            case "karma" -> { // the black diamond marks of Karma crawling over one side of the body
                float up = Math.min(1F, age / 20F);
                for (int i = 0; i < 26; i++) {
                    float y = 1.95F - (i / 26F) * 1.5F * up, x = 0.12F + (i % 3) * 0.11F;
                    ps.pushPose();
                    ps.translate(x, y, i % 2 == 0 ? 0.3 : -0.3);
                    ps.mulPose(Axis.ZP.rotationDegrees(45));
                    g.box(ps, -0.045F, -0.045F, -0.012F, 0.09F, 0.09F, 0.024F, INK, 1F);
                    ps.popPose();
                }
                g.flames(ps, age, 0.75F, 0x281040, 0.25F * fade);
            }
            default -> g.impact(ps, e.kind(), age, s, e.getId() * 7919L);
        }
    }
}
