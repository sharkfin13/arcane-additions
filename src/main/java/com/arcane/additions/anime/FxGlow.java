package com.arcane.additions.anime;

import com.arcane.additions.ArcaneAdditions;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** Light added on top of the solid shapes: halos, spinning chakra, wind blades, flames and shock rings. */
final class FxGlow {
    private static final ResourceLocation GLOW = tex("fx_glow"), SWIRL = tex("fx_swirl"), BLADES = tex("fx_blades"),
            RING = tex("fx_ring"), BOLT = tex("fx_bolt"), FLAME = tex("fx_flame");

    private static ResourceLocation tex(String n) {
        return new ResourceLocation(ArcaneAdditions.MODID, "textures/entity/" + n + ".png");
    }

    private final PoseStack ps;
    private final MultiBufferSource buffers;

    private FxGlow(PoseStack ps, MultiBufferSource buffers) {
        this.ps = ps;
        this.buffers = buffers;
    }

    /** The pose is at the shape's position and not turned yet. */
    static void draw(FxEntity e, PoseStack ps, MultiBufferSource buffers, float age, float fade) {
        FxGlow g = new FxGlow(ps, buffers);
        float s = e.size();
        int c = e.color();
        float pulse = 1 + 0.08F * Mth.sin(age * 1.7F);
        switch (e.kind()) {
            case "rasen", "wakusei" -> g.rasen(age, s, c, fade, pulse);
            case "vanish" -> {
                if (age < 6) g.rasen(age, s, c, fade, pulse);
            }
            case "shuriken" -> {
                g.board(GLOW, s * 3.2F * pulse, 0, c, 0.8F * fade);
                g.board(SWIRL, s * 1.5F, age * 40, 0xFFFFFF, 0.8F * fade);
                g.flat(BLADES, s * 3.0F, 0, age * 43, 0xFFFFFF, 0.95F * fade);
                g.flat(BLADES, s * 2.3F, 0.02F, -age * 29, c, 0.8F * fade);
            }
            case "gather" -> {
                float grow = Math.min(1F, age / 30F);
                g.board(GLOW, s * (0.8F + 2.2F * grow) * pulse, 0, 0xC0305A, 0.9F);
                for (int i = 0; i < 2; i++) {
                    float t = (age * 0.06F + i * 0.5F) % 1F;
                    g.board(RING, s * 3.5F * (1 - t), 0, 0xE070FF, t);
                }
                g.board(SWIRL, s * 1.6F * grow, -age * 25, 0xFF80C0, 0.7F);
            }
            case "sphere", "orb" -> {
                g.board(GLOW, s * 2.2F * pulse, 0, c, 0.75F * fade);
                g.board(SWIRL, s * 1.1F, age * 33, c, 0.7F * fade);
            }
            case "chidori", "arc" -> {
                int frame = (e.tickCount + e.getId()) & 1;
                if (e.host() >= 0) ps.translate(0, 1, 0);
                g.board(GLOW, s * 1.8F * pulse, 0, c, 0.85F * fade);
                g.quad(BOLT, s * 1.9F, (e.tickCount * 137) % 360, 0xFFFFFF, 0.95F * fade, frame * 0.5F, 0, frame * 0.5F + 0.5F, 1, true);
                g.quad(BOLT, s * 1.3F, (e.tickCount * 71) % 360, c, fade, (1 - frame) * 0.5F, 0, (1 - frame) * 0.5F + 0.5F, 1, true);
            }
            case "fireball", "lava", "gokakyu" -> {
                g.board(GLOW, s * 2.6F * pulse, 0, 0xFF7A18, 0.9F);
                for (int i = 0; i < 7; i++) g.flame(age + i * 3, s * (0.55F + (i % 3) * 0.2F), Mth.sin(i * 2.4F) * s * 0.5F,
                        Mth.cos(i * 1.7F) * s * 0.4F, Mth.cos(i * 2.4F) * s * 0.5F, i % 2 == 0 ? 0xFF9020 : 0xFF4008);
            }
            case "dome" -> {
                float t = Math.min(1F, age / 14F);
                g.board(GLOW, s * (1.2F + t * 1.6F), 0, c, Math.max(0F, 1 - age / 30F));
                g.flat(RING, s * (0.4F + t * 1.5F), 0.2F, 0, 0xFFFFFF, 1 - t);
                g.board(RING, s * (0.3F + t * 1.2F), 0, c, 1 - t);
            }
            case "vortex" -> {
                float r = s * Math.min(1F, 0.3F + age / 10F);
                g.board(GLOW, r * 1.7F * pulse, 0, c, 0.6F);
                g.board(SWIRL, r * 1.15F, age * 37, 0xFFFFFF, 0.85F);
                g.board(SWIRL, r * 0.8F, -age * 53, c, 0.85F);
                g.flat(BLADES, r * 1.5F, 0, age * 31, 0xFFFFFF, 0.7F);
                g.flat(RING, r * 1.3F, 0, 0, c, 0.8F);
            }
            case "crater", "pulse", "windpress" -> {
                float t = (age % 14) / 14F;
                g.flat(RING, s * 0.5F + t * s * 3, 0.15F, 0, c, 1 - t);
            }
            case "kirin" -> g.board(GLOW, s * 3.5F * pulse, 0, c, 0.7F);
            case "cloak1", "cloak2", "cloak3", "chakra", "sixpaths", "sagemark" -> {
                int col = e.kind().equals("sixpaths") ? 0xFFC828 : c;
                for (int i = 0; i < 6; i++) g.flame(age + i * 2, 0.6F, Mth.cos(i * 1.05F) * 0.55F, 0.7F + (i % 2) * 0.35F, Mth.sin(i * 1.05F) * 0.55F, col, 0.6F * fade);
                ps.translate(0, 1, 0);
                g.board(GLOW, 1.8F * pulse, 0, col, 0.35F * fade);
            }
            default -> FxImpact.lights(new FxImpact.Pen() {
                @Override
                public void face(float[] p, int color) {}

                @Override
                public void light(String tex, float y, float r, float spin, int color, float a, boolean flat) {
                    ResourceLocation t = switch (tex) {
                        case "swirl" -> SWIRL;
                        case "ring" -> RING;
                        case "blades" -> BLADES;
                        default -> GLOW;
                    };
                    if (flat) {
                        g.flat(t, r, y + 0.05F, spin, color, a * fade);
                    } else {
                        ps.pushPose();
                        ps.translate(0, y, 0);
                        g.board(t, r, spin, color, a * fade);
                        ps.popPose();
                    }
                }
            }, e.kind(), age, fade < 1F && e.kind().endsWith("shuriken") ? s * 0.45F : s);
        }
    }

    private void rasen(float age, float s, int c, float fade, float pulse) {
        board(GLOW, s * 3.0F * pulse, 0, c, 0.85F * fade);
        board(GLOW, s * 1.2F, 0, 0xFFFFFF, 0.8F * fade);
        board(SWIRL, s * 1.45F, age * 47, 0xFFFFFF, 0.9F * fade);
        board(SWIRL, s * 1.9F, -age * 31, c, 0.8F * fade);
    }

    private void flame(float age, float r, float x, float y, float z, int c) {
        flame(age, r, x, y, z, c, 0.85F);
    }

    private void flame(float age, float r, float x, float y, float z, int c, float a) {
        int f = ((int) age) & 7;
        float u = (f % 4) / 4F, v = (f / 4) / 2F;
        ps.pushPose();
        ps.translate(x, y, z);
        quad(FLAME, r, 0, c, a, u, v, u + 0.25F, v + 0.5F, true);
        ps.popPose();
    }

    private void board(ResourceLocation t, float r, float spin, int c, float a) {
        quad(t, r, spin, c, a, 0, 0, 1, 1, true);
    }

    /** A square lying flat, turning about the up axis. */
    private void flat(ResourceLocation t, float r, float y, float spin, int c, float a) {
        ps.pushPose();
        ps.translate(0, y, 0);
        ps.mulPose(Axis.YP.rotationDegrees(spin));
        ps.mulPose(Axis.XP.rotationDegrees(90));
        quad(t, r, 0, c, a, 0, 0, 1, 1, false);
        ps.popPose();
    }

    private void quad(ResourceLocation t, float r, float spin, int c, float a, float u0, float v0, float u1, float v1, boolean facing) {
        if (a <= 0.02F || r <= 0.01F) return;
        a = Math.min(1F, a);
        // additive: brightness is the only way to fade
        float cr = ((c >> 16) & 255) / 255F * a, cg = ((c >> 8) & 255) / 255F * a, cb = (c & 255) / 255F * a;
        ps.pushPose();
        if (facing) {
            ps.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
            ps.mulPose(Axis.ZP.rotationDegrees(spin));
        }
        VertexConsumer vc = buffers.getBuffer(RenderType.eyes(t));
        Matrix4f m = ps.last().pose();
        Matrix3f n = ps.last().normal();
        vert(vc, m, n, -r, -r, u0, v1, cr, cg, cb);
        vert(vc, m, n, r, -r, u1, v1, cr, cg, cb);
        vert(vc, m, n, r, r, u1, v0, cr, cg, cb);
        vert(vc, m, n, -r, r, u0, v0, cr, cg, cb);
        vert(vc, m, n, -r, r, u0, v0, cr, cg, cb);
        vert(vc, m, n, r, r, u1, v0, cr, cg, cb);
        vert(vc, m, n, r, -r, u1, v1, cr, cg, cb);
        vert(vc, m, n, -r, -r, u0, v1, cr, cg, cb);
        ps.popPose();
    }

    private static void vert(VertexConsumer vc, Matrix4f m, Matrix3f n, float x, float y, float u, float v, float r, float g, float b) {
        vc.vertex(m, x, y, 0).color(r, g, b, 1F).uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
    }
}
