package com.arcane.additions.anime;

import com.arcane.additions.ArcaneAdditions;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** Draws the jutsu shapes from plain coloured faces (no art needed). */
public class FxRenderer extends EntityRenderer<FxEntity> {
    private static final ResourceLocation WHITE = new ResourceLocation(ArcaneAdditions.MODID, "textures/entity/fx_white.png");

    private VertexConsumer vc;
    private Matrix4f pose;
    private Matrix3f normal;

    public FxRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public ResourceLocation getTextureLocation(FxEntity e) {
        return WHITE;
    }

    @Override
    public void render(FxEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buffers, int light) {
        ps.pushPose();
        Entity host = e.host() < 0 ? null : e.level().getEntity(e.host());
        boolean attached = host != null && !e.kind().equals("sphere") && !e.kind().equals("rasen") && !e.kind().equals("orb")
                && !e.kind().equals("arc") && !e.kind().equals("shuriken");
        if (attached) { // stick smoothly to the body it surrounds
            Vec3 h = host.getPosition(pt), me = e.getPosition(pt);
            double up = e.kind().equals("sharingan") ? host.getBbHeight() + 0.5 : e.kind().equals("rock") ? host.getBbHeight() * 0.5 : 0;
            ps.translate(h.x - me.x, h.y + up - me.y, h.z - me.z);
            yaw = host.getViewYRot(pt);
        }
        float age = e.tickCount + pt;
        float s = e.size();
        int c = e.color();
        // your own big shapes stay faint in first person so you can still see
        float fade = host != null && host == Minecraft.getInstance().player && Minecraft.getInstance().options.getCameraType().isFirstPerson() ? 0.25F : 1F;
        vc = buffers.getBuffer(RenderType.entityTranslucent(WHITE));
        ps.mulPose(Axis.YP.rotationDegrees(-yaw));
        switch (e.kind()) {
            case "rasen" -> {
                sphere(ps, s * 0.55F, 0xFFFFFF, 0.9F);
                sphere(ps, s * 0.95F, c, 0.45F * fade);
                for (int i = 0; i < 3; i++) {
                    ps.pushPose();
                    ps.mulPose(Axis.YP.rotationDegrees(age * 40 + i * 60));
                    ps.mulPose(Axis.XP.rotationDegrees(i * 60 + age * 23));
                    ring(ps, s * 1.15F, s * 0.09F, 0xE8FBFF, 0.8F);
                    ps.popPose();
                }
            }
            case "shuriken" -> {
                sphere(ps, s * 0.45F, 0xFFFFFF, 0.95F);
                sphere(ps, s * 0.75F, c, 0.5F);
                ps.mulPose(Axis.YP.rotationDegrees(age * 47));
                for (int i = 0; i < 4; i++) {
                    ps.pushPose();
                    ps.mulPose(Axis.YP.rotationDegrees(i * 90));
                    bind(ps);
                    float r = s * 2.2F;
                    quad(0.1F * s, 0, 0.35F * s, r * 0.55F, 0, 0.55F * s, r, 0, -0.15F * s, 0.2F * s, 0, -0.3F * s, c, 0.75F);
                    ps.popPose();
                }
            }
            case "sphere", "orb" -> {
                float core = 0.55F;
                sphere(ps, s * 0.6F, c, 0.95F);
                sphere(ps, s * (0.85F + 0.05F * Mth.sin(age)), c, 0.4F * core);
            }
            case "arc" -> {
                if (e.host() >= 0) ps.translate(0, 1, 0);
                java.util.Random r = new java.util.Random(e.getId() * 31L + e.tickCount);
                for (int b = 0; b < 7; b++) {
                    float x = 0, y = 0, z = 0;
                    for (int k = 0; k < 4; k++) {
                        float nx = x + (r.nextFloat() - 0.5F) * s * 1.3F, ny = y + (r.nextFloat() - 0.5F) * s * 1.3F, nz = z + (r.nextFloat() - 0.5F) * s * 1.3F;
                        beam(ps, x, y, z, nx, ny, nz, 0.035F * (4 - k) * 0.5F, k == 0 ? 0xFFFFFF : c, 0.95F);
                        x = nx; y = ny; z = nz;
                    }
                }
                sphere(ps, s * 0.25F, 0xFFFFFF, 0.8F);
            }
            case "chakra" -> flames(ps, age, s, c, 0.35F * fade);
            case "blackflame" -> {
                flames(ps, age, 1.1F, c, 0.9F);
            }
            case "cloak1", "cloak2", "cloak3" -> {
                int tails = e.kind().charAt(5) - '0';
                flames(ps, age, s * 0.8F, c, 0.35F * fade);
                for (int sd = -1; sd <= 1; sd += 2) box(ps, sd * 0.25F - 0.07F, 2.0F, -0.07F, 0.14F, 0.45F, 0.14F, c, 0.7F * fade);
                for (int i = 0; i < tails; i++) tail(ps, age, i, tails, 0.9F, 1.0F, c, 0.65F);
            }
            case "human_rib" -> susanoo(ps, age, s / 3.6F, c, 0.55F * fade, 1);
            case "human_skel" -> susanoo(ps, age, s / 3.8F, c, 0.5F * fade, 2);
            case "human_full" -> susanoo(ps, age, s / 4.2F, c, 0.55F * fade, 3);
            case "kurama" -> kurama(ps, age, s, c, 0.6F * fade);
            case "toad" -> toad(ps, age, s);
            case "dragon" -> {
                ps.mulPose(Axis.XP.rotationDegrees(e.getXRot()));
                dragon(ps, age, s, c);
            }
            case "dome" -> {
                float r = s * Math.min(1F, age / 8F);
                sphere(ps, r, c, Math.max(0.05F, 0.35F - age * 0.012F));
            }
            case "rock" -> {
                sphere(ps, s, c, 1F);
                for (int i = 0; i < 14; i++) {
                    ps.pushPose();
                    ps.mulPose(Axis.YP.rotationDegrees(i * 137.5F + age * 3));
                    ps.mulPose(Axis.XP.rotationDegrees(i * 71F));
                    box(ps, -s * 0.2F, s * 0.8F, -s * 0.2F, s * 0.4F, s * 0.35F, s * 0.4F, i % 2 == 0 ? 0x57483A : 0x7C6A55, 1F);
                    ps.popPose();
                }
            }
            case "arrow" -> {
                ps.mulPose(Axis.XP.rotationDegrees(e.getXRot()));
                beam(ps, 0, 0, -3 * s, 0, 0, s, 0.12F * s, 0xFFFFFF, 1F);
                beam(ps, 0, 0, -3 * s, 0, 0, s, 0.3F * s, c, 0.55F);
                for (int sd = -1; sd <= 1; sd += 2) {
                    beam(ps, 0, 0, 1.6F * s, sd * 0.7F * s, 0, 0.5F * s, 0.14F * s, c, 0.8F);
                    beam(ps, 0, 0, 1.6F * s, 0, sd * 0.7F * s, 0.5F * s, 0.14F * s, c, 0.8F);
                }
            }
            case "sharingan" -> {
                ps.mulPose(Axis.XP.rotationDegrees(90));
                ps.mulPose(Axis.YP.rotationDegrees(age * 12));
                ring(ps, s, s * 0.1F, 0x100004, 1F);
                ring(ps, s * 0.55F, s * 0.05F, 0x100004, 1F);
                bind(ps);
                quad(-s, 0, -s * 0.4F, -s * 0.4F, 0, -s, s * 0.4F, 0, -s, s, 0, -s * 0.4F, 0xC00818, 0.75F);
                quad(s, 0, s * 0.4F, s * 0.4F, 0, s, -s * 0.4F, 0, s, -s, 0, s * 0.4F, 0xC00818, 0.75F);
                quad(-s, 0, -s * 0.4F, s, 0, -s * 0.4F, s, 0, s * 0.4F, -s, 0, s * 0.4F, 0xC00818, 0.75F);
                for (int i = 0; i < 3; i++) {
                    ps.pushPose();
                    ps.mulPose(Axis.YP.rotationDegrees(i * 120));
                    box(ps, -s * 0.12F, 0.01F, s * 0.45F, s * 0.24F, 0.03F, s * 0.24F, 0x100004, 1F);
                    ps.popPose();
                }
            }
            default -> { }
        }
        ps.popPose();
    }

    private void flames(PoseStack ps, float age, float s, int c, float a) {
        for (int i = 0; i < 12; i++) {
            float ang = i * Mth.TWO_PI / 12 + age * 0.05F;
            float h = s * (1.6F + 0.8F * Mth.sin(age * 0.5F + i * 2.1F));
            float x = Mth.cos(ang) * 0.55F * s, z = Mth.sin(ang) * 0.55F * s;
            float w = 0.22F * s, tx = -Mth.sin(ang) * w, tz = Mth.cos(ang) * w;
            bind(ps);
            quad(x - tx, 0.05F, z - tz, x + tx, 0.05F, z + tz, x * 1.25F, h, z * 1.25F, x * 1.25F, h, z * 1.25F, c, a);
        }
    }

    /** A chain of boxes that sways: one tail. */
    private void tail(PoseStack ps, float age, int i, int of, float y, float s, int c, float a) {
        float spread = of == 1 ? 0 : (i - (of - 1) / 2F) * (120F / of);
        float x = 0, yy = y * s, z = -0.3F * s;
        for (int k = 1; k <= 8; k++) {
            float sway = Mth.sin(age * 0.18F + i * 1.7F + k * 0.6F) * 0.14F * s;
            float nx = x + Mth.sin(spread * Mth.DEG_TO_RAD) * 0.32F * s + sway;
            float ny = yy + (k < 4 ? 0.02F : 0.24F) * s;
            float nz = z - 0.3F * s * Mth.cos(spread * Mth.DEG_TO_RAD * 0.6F);
            beam(ps, x, yy, z, nx, ny, nz, (0.14F + 0.1F * Mth.sin(k / 8F * Mth.PI)) * s, c, a);
            x = nx; yy = ny; z = nz;
        }
    }

    private void kurama(PoseStack ps, float age, float s, int c, float a) {
        ps.scale(s, s, s);
        // legs, body, chest, neck, head, snout, ears, eyes, mouth, nine tails
        for (int sx = -1; sx <= 1; sx += 2) {
            box(ps, sx * 1.1F - 0.3F, 0, 0.5F, 0.6F, 1.8F, 0.6F, c, a);
            box(ps, sx * 1.1F - 0.35F, 0, -1.6F, 0.7F, 1.5F, 0.9F, c, a);
        }
        box(ps, -1.0F, 1.2F, -1.6F, 2.0F, 1.5F, 2.2F, c, a);
        box(ps, -1.2F, 1.7F, -0.2F, 2.4F, 2.0F, 1.3F, c, a);
        box(ps, -0.75F, 3.4F, 0.1F, 1.5F, 1.2F, 1.3F, c, a);
        box(ps, -0.4F, 3.5F, 1.4F, 0.8F, 0.55F, 0.8F, c, a);
        box(ps, -0.38F, 3.25F, 1.4F, 0.76F, 0.18F, 0.7F, c, a);
        for (int sx = -1; sx <= 1; sx += 2) {
            box(ps, sx * 0.55F - 0.18F, 4.55F, 0.3F, 0.36F, 0.8F, 0.25F, c, a);
            box(ps, sx * 0.55F - 0.09F, 5.3F, 0.35F, 0.18F, 0.55F, 0.15F, c, a);
            box(ps, sx * 0.38F - 0.16F, 4.15F, 1.38F, 0.32F, 0.13F, 0.05F, 0xC8101C, 1F);
            box(ps, sx * 0.38F - 0.04F, 4.15F, 1.42F, 0.08F, 0.13F, 0.03F, 0x100000, 1F);
        }
        for (int i = 0; i < 9; i++) tail(ps, age, i, 9, 1.8F, 1.5F, c, a * 0.9F);
    }

    /** Susanoo: stage 1 ribs and arm, 2 whole skeleton, 3 armoured warrior with sword and mirror. */
    private void susanoo(PoseStack ps, float age, float s, int c, float a, int stage) {
        ps.scale(s * 2.2F, s * 2.2F, s * 2.2F);
        ps.translate(0, -0.5, 0); // so the rib cage closes around the caster
        int dark = shade(c, 0.6F), bright = shade(c, 1.45F);
        box(ps, -0.1F, 0.6F, -0.55F, 0.2F, 2.0F, 0.2F, c, a); // spine
        for (int k = 0; k < 5; k++) {
            float y = 0.95F + k * 0.27F, w = 0.75F - Math.abs(k - 2) * 0.07F;
            for (int sd = -1; sd <= 1; sd += 2) {
                beam(ps, 0, y, -0.45F, sd * w, y - 0.05F, -0.15F, 0.055F, bright, a);
                beam(ps, sd * w, y - 0.05F, -0.15F, sd * w * 0.8F, y - 0.1F, 0.45F, 0.055F, bright, a);
                beam(ps, sd * w * 0.8F, y - 0.1F, 0.45F, sd * 0.1F, y - 0.15F, 0.6F, 0.045F, bright, a);
            }
        }
        // skull with horns and glowing eyes
        float hy = 2.6F;
        box(ps, -0.32F, hy, -0.6F, 0.64F, 0.55F, 0.6F, c, a);
        box(ps, -0.2F, hy - 0.18F, -0.45F, 0.4F, 0.18F, 0.45F, dark, a);
        for (int sd = -1; sd <= 1; sd += 2) {
            box(ps, sd * 0.15F - 0.07F, hy + 0.25F, 0.0F, 0.14F, 0.09F, 0.02F, 0xFFF27A, 1F);
            beam(ps, sd * 0.25F, hy + 0.5F, -0.35F, sd * 0.55F, hy + 1.0F, -0.3F, 0.07F, bright, a);
        }
        // arms
        float breathe = Mth.sin(age * 0.12F) * 0.06F;
        for (int sd = -1; sd <= 1; sd += 2) {
            if (stage == 1 && sd < 0) continue;
            beam(ps, sd * 0.6F, 2.25F, -0.45F, sd * 1.3F, 1.7F + breathe, -0.2F, 0.13F, c, a);
            beam(ps, sd * 1.3F, 1.7F + breathe, -0.2F, sd * 1.35F, 1.85F + breathe, 0.75F, 0.11F, c, a);
            box(ps, sd * 1.35F - 0.17F, 1.7F + breathe, 0.7F, 0.34F, 0.34F, 0.34F, bright, a);
        }
        if (stage >= 3) {
            box(ps, -0.8F, 1.0F, -0.2F, 1.6F, 1.35F, 0.45F, dark, a * 0.7F); // breastplate
            box(ps, -0.42F, hy + 0.42F, -0.68F, 0.84F, 0.28F, 0.75F, dark, a); // helmet
            box(ps, -0.06F, hy + 0.7F, -0.4F, 0.12F, 0.6F, 0.12F, bright, a);
            for (int sd = -1; sd <= 1; sd += 2) {
                box(ps, sd * 1.05F - 0.4F, 2.05F, -0.7F, 0.8F, 0.3F, 0.75F, dark, a); // shoulder guards
                box(ps, sd * 0.5F - 0.28F, 0.0F, -0.45F, 0.56F, 0.9F, 0.45F, dark, a * 0.7F); // skirt armour
            }
            beam(ps, 1.35F, 1.9F, 0.9F, 1.9F, 4.4F, 1.1F, 0.1F, 0xFFC04A, 0.9F); // Totsuka blade
            ps.pushPose(); // Yata mirror
            ps.translate(-1.35, 1.9, 1.15);
            ps.mulPose(Axis.XP.rotationDegrees(90));
            ring(ps, 0.55F, 0.09F, bright, a);
            ring(ps, 0.3F, 0.3F, dark, a * 0.6F);
            ps.popPose();
        }
    }

    private void toad(PoseStack ps, float age, float s) {
        ps.scale(s, s, s);
        int red = 0xB6402A, belly = 0xE8CFA0;
        box(ps, -1.5F, 0.6F, -1.6F, 3.0F, 1.8F, 2.8F, red, 1F);
        box(ps, -1.2F, 0.5F, 1.2F, 2.4F, 1.4F, 0.2F, belly, 1F);
        box(ps, -1.25F, 2.4F, -0.2F, 2.5F, 1.0F, 1.7F, red, 1F);
        box(ps, -1.2F, 2.45F, 1.5F, 2.4F, 0.12F, 0.05F, 0x401008, 1F);
        for (int sd = -1; sd <= 1; sd += 2) {
            box(ps, sd * 0.8F - 0.4F, 3.35F, 0.5F, 0.8F, 0.6F, 0.6F, red, 1F);
            box(ps, sd * 0.8F - 0.25F, 3.45F, 1.1F, 0.5F, 0.35F, 0.05F, 0xF5C83C, 1F);
            box(ps, sd * 0.8F - 0.18F, 3.57F, 1.15F, 0.36F, 0.1F, 0.02F, 0x100800, 1F);
            box(ps, sd * 1.7F - 0.45F, 0, -0.9F, 0.9F, 1.2F, 1.9F, red, 1F);
            box(ps, sd * 1.3F - 0.3F, 0, 0.9F, 0.6F, 1.0F, 0.7F, red, 1F);
        }
        box(ps, -1.65F, 1.0F, -1.75F, 3.3F, 1.0F, 0.5F, 0x23345C, 1F); // vest
        beam(ps, -1.2F, 3.0F, 1.6F, 1.6F, 3.1F, 1.7F, 0.09F, 0x8A6A2A, 1F); // pipe
    }

    private void dragon(PoseStack ps, float age, float s, int c) {
        float px = 0, py = 0, pz = 0;
        for (int k = 1; k <= 16; k++) {
            float nx = Mth.sin(k * 0.55F - age * 0.6F) * 0.7F * s, ny = Mth.cos(k * 0.45F - age * 0.6F) * 0.35F * s, nz = -k * 0.55F * s;
            beam(ps, px, py, pz, nx, ny, nz, 0.42F * s * (1 - k / 20F), c, 0.85F);
            px = nx; py = ny; pz = nz;
        }
        box(ps, -0.55F * s, -0.3F * s, -0.2F * s, 1.1F * s, 0.75F * s, 0.9F * s, c, 0.95F);
        box(ps, -0.4F * s, -0.65F * s, 0.1F * s, 0.8F * s, 0.2F * s, 1.0F * s, c, 0.95F);
        box(ps, -0.4F * s, 0.0F, 0.7F * s, 0.8F * s, 0.3F * s, 0.55F * s, c, 0.95F);
        for (int sd = -1; sd <= 1; sd += 2) {
            box(ps, sd * 0.33F * s - 0.09F * s, 0.25F * s, 0.71F * s, 0.18F * s, 0.14F * s, 0.02F * s, 0xFFF27A, 1F);
            beam(ps, sd * 0.35F * s, 0.45F * s, 0.1F * s, sd * 0.8F * s, 1.1F * s, -0.6F * s, 0.1F * s, 0xF0E8D0, 1F);
            beam(ps, sd * 0.4F * s, 0.0F, 1.2F * s, sd * 1.3F * s, -0.1F * s, 0.3F * s, 0.04F * s, c, 0.9F);
        }
    }

    // ---- primitives ----

    private static int shade(int c, float f) {
        int r = Math.min(255, (int) ((c >> 16 & 255) * f)), g = Math.min(255, (int) ((c >> 8 & 255) * f)), b = Math.min(255, (int) ((c & 255) * f));
        return r << 16 | g << 8 | b;
    }

    private void bind(PoseStack ps) {
        pose = ps.last().pose();
        normal = ps.last().normal();
    }

    private void v(float x, float y, float z, int c, float a) {
        vc.vertex(pose, x, y, z).color((c >> 16 & 255) / 255F, (c >> 8 & 255) / 255F, (c & 255) / 255F, a)
                .uv(0.5F, 0.5F).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                .normal(normal, 0, 1, 0).endVertex();
    }

    private void quad(float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3, float z3, float x4, float y4, float z4, int c, float a) {
        v(x1, y1, z1, c, a);
        v(x2, y2, z2, c, a);
        v(x3, y3, z3, c, a);
        v(x4, y4, z4, c, a);
    }

    private void box(PoseStack ps, float x, float y, float z, float w, float h, float d, int c, float a) {
        bind(ps);
        float X = x + w, Y = y + h, Z = z + d;
        int side = shade(c, 0.82F), low = shade(c, 0.65F);
        quad(x, Y, z, X, Y, z, X, Y, Z, x, Y, Z, c, a);
        quad(x, y, z, x, y, Z, X, y, Z, X, y, z, low, a);
        quad(x, y, Z, x, Y, Z, X, Y, Z, X, y, Z, side, a);
        quad(x, y, z, X, y, z, X, Y, z, x, Y, z, side, a);
        quad(x, y, z, x, Y, z, x, Y, Z, x, y, Z, low, a);
        quad(X, y, z, X, y, Z, X, Y, Z, X, Y, z, low, a);
    }

    /** A square rod from one point to another. */
    private void beam(PoseStack ps, float x1, float y1, float z1, float x2, float y2, float z2, float r, int c, float a) {
        float dx = x2 - x1, dy = y2 - y1, dz = z2 - z1;
        float len = Mth.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1e-4F) return;
        ps.pushPose();
        ps.translate(x1, y1, z1);
        ps.mulPose(Axis.YP.rotation((float) Math.atan2(dx, dz)));
        ps.mulPose(Axis.XP.rotation((float) -Math.asin(dy / len)));
        box(ps, -r, -r, 0, r * 2, r * 2, len, c, a);
        ps.popPose();
    }

    private void sphere(PoseStack ps, float r, int c, float a) {
        bind(ps);
        int la = 10, lo = 16;
        for (int i = 0; i < la; i++) {
            float t0 = Mth.PI * i / la - Mth.HALF_PI, t1 = Mth.PI * (i + 1) / la - Mth.HALF_PI;
            int col = shade(c, 0.75F + 0.3F * i / la);
            for (int j = 0; j < lo; j++) {
                float p0 = Mth.TWO_PI * j / lo, p1 = Mth.TWO_PI * (j + 1) / lo;
                quad(r * Mth.cos(t0) * Mth.cos(p0), r * Mth.sin(t0), r * Mth.cos(t0) * Mth.sin(p0),
                        r * Mth.cos(t0) * Mth.cos(p1), r * Mth.sin(t0), r * Mth.cos(t0) * Mth.sin(p1),
                        r * Mth.cos(t1) * Mth.cos(p1), r * Mth.sin(t1), r * Mth.cos(t1) * Mth.sin(p1),
                        r * Mth.cos(t1) * Mth.cos(p0), r * Mth.sin(t1), r * Mth.cos(t1) * Mth.sin(p0), col, a);
            }
        }
    }

    /** A flat ring lying in the XZ plane. */
    private void ring(PoseStack ps, float r, float w, int c, float a) {
        bind(ps);
        int n = 28;
        for (int i = 0; i < n; i++) {
            float p0 = Mth.TWO_PI * i / n, p1 = Mth.TWO_PI * (i + 1) / n, o = r + w, in = Math.max(0, r - w);
            quad(in * Mth.cos(p0), 0, in * Mth.sin(p0), o * Mth.cos(p0), 0, o * Mth.sin(p0),
                    o * Mth.cos(p1), 0, o * Mth.sin(p1), in * Mth.cos(p1), 0, in * Mth.sin(p1), c, a);
        }
    }
}
