package com.arcane.additions.anime.client;

import com.arcane.additions.ArcaneAdditions;
import com.arcane.additions.TraitClient;
import com.arcane.additions.anime.FxImpact;
import com.arcane.additions.anime.MorphData;
import com.arcane.additions.anime.MorphModels;
import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderArmEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Draws a transformed player: an animal or a dragon instead of the player, or the one Toga has turned into. */
@Mod.EventBusSubscriber(modid = ArcaneAdditions.MODID, value = Dist.CLIENT)
public class MorphRenderer {
    private static final ResourceLocation WHITE = new ResourceLocation(ArcaneAdditions.MODID, "textures/entity/fx_white.png");

    /** The stand-in that is drawn for a disguised player. */
    private record Dummy(MorphData.Look look, ClientLevel level, LivingEntity body) {}

    private static final Map<UUID, Dummy> DUMMIES = new HashMap<>();

    private static boolean isShape(String kind) {
        return kind.equals("dragon") || kind.equals("cow") || kind.equals("eel") || kind.equals("ape");
    }

    private static boolean isDummy(Entity e) {
        for (Dummy d : DUMMIES.values()) {
            if (d.body == e) return true;
        }
        return false;
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onRender(RenderPlayerEvent.Pre e) {
        Player p = e.getEntity();
        if (isDummy(p) || p.isSpectator() || p.isInvisible()) return;
        MorphData.Look look = MorphData.get(p.getUUID());
        if (look == null) return;
        float pt = e.getPartialTick();
        PoseStack ps = e.getPoseStack();
        if (isShape(look.kind())) {
            e.setCanceled(true);
            shape(p, look.kind(), pt, ps, e.getMultiBufferSource(), e.getPackedLight());
        } else if (look.kind().equals("toga")) {
            LivingEntity body = dummy(p, look);
            if (body != null && disguise(p, body, pt, ps, e.getMultiBufferSource(), e.getPackedLight())) e.setCanceled(true);
        }
    }

    /** How much the pose stack is already scaled upwards (Pehkui may have done it). */
    private static float poseScale(PoseStack ps) {
        Vector3f v = new Vector3f(0F, 1F, 0F);
        ps.last().pose().transformDirection(v);
        float len = v.length();
        return Float.isNaN(len) || len < 0.05F ? 1F : len;
    }

    private static void shape(Player p, String kind, float pt, PoseStack ps, MultiBufferSource buffers, int light) {
        float bodyYaw = Mth.rotLerp(pt, p.yBodyRotO, p.yBodyRot);
        float headYaw = Mth.rotLerp(pt, p.yHeadRotO, p.yHeadRot);
        float net = Mth.clamp(Mth.wrapDegrees(headYaw - bodyYaw), -70F, 70F);
        float pitch = Mth.lerp(pt, p.xRotO, p.getXRot());
        float amount = p.isPassenger() ? 0F : Math.min(1F, p.walkAnimation.speed(pt));
        float swing = p.walkAnimation.position(pt);
        boolean air = !p.onGround() && !p.isInWater() && !p.isPassenger();
        ps.pushPose();
        float scale = TraitClient.sizeOf(p, pt) / poseScale(ps);
        if (Math.abs(scale - 1F) >= 0.001F) ps.scale(scale, scale, scale);
        ps.mulPose(Axis.YP.rotationDegrees(-bodyYaw));
        if (p.deathTime > 0) ps.mulPose(Axis.ZP.rotationDegrees(Math.min(1F, (p.deathTime + pt) / 16F) * 90F));
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE));
        Matrix4f pose = ps.last().pose();
        Matrix3f normal = ps.last().normal();
        int overlay = LivingEntityRenderer.getOverlayCoords(p, 0F);
        // Mth.wrap: head turn is to the right in the game, to the left in the model
        MorphModels.draw(pen(vc, pose, normal, light, overlay), kind, swing, amount, p.tickCount + pt,
                -net * Mth.DEG_TO_RAD, pitch * Mth.DEG_TO_RAD, p.getAttackAnim(pt), air);
        ps.popPose();
    }

    private static FxImpact.Pen pen(VertexConsumer vc, Matrix4f pose, Matrix3f normal, int light, int overlay) {
        return new FxImpact.Pen() {
            @Override
            public void face(float[] v, int c) {
                Vector3f a = new Vector3f(v[6] - v[0], v[7] - v[1], v[8] - v[2]);
                Vector3f n = a.cross(new Vector3f(v[9] - v[3], v[10] - v[4], v[11] - v[5]));
                if (n.lengthSquared() < 1.0E-12F) n.set(0F, 1F, 0F);
                else n.normalize();
                for (int i = 0; i < 4; i++) {
                    vc.vertex(pose, v[i * 3], v[i * 3 + 1], v[i * 3 + 2])
                            .color((c >> 16) & 255, (c >> 8) & 255, c & 255, 255)
                            .uv(i == 1 || i == 2 ? 1F : 0F, i > 1 ? 1F : 0F)
                            .overlayCoords(overlay).uv2(light)
                            .normal(normal, n.x, n.y, n.z).endVertex();
                }
            }

            @Override
            public void light(String tex, float y, float r, float spin, int c, float alpha, boolean flat) {
            }
        };
    }

    // ---- Toga: the other one's body ------------------------------------

    private static LivingEntity dummy(Player wearer, MorphData.Look look) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return null;
        Dummy d = DUMMIES.get(wearer.getUUID());
        if (d != null && d.level == level && d.look.equals(look)) return d.body;
        LivingEntity body = null;
        if (look.type().equals("minecraft:player")) {
            body = new RemotePlayer(level, new GameProfile(look.target(), look.name())) {
                @Override
                public boolean isModelPartShown(PlayerModelPart part) {
                    return true;
                }
            };
        } else {
            var made = EntityType.byString(look.type()).map(t -> t.create(level)).orElse(null);
            if (made instanceof LivingEntity l) body = l;
        }
        if (body == null) return null;
        // the clothes of the other one, as far as they can be seen
        if (level.getEntity(look.targetId()) instanceof LivingEntity t) {
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                if (slot.getType() == EquipmentSlot.Type.ARMOR) body.setItemSlot(slot, t.getItemBySlot(slot).copy());
            }
        }
        DUMMIES.put(wearer.getUUID(), new Dummy(look, level, body));
        return body;
    }

    @SuppressWarnings("unchecked")
    private static boolean disguise(Player p, LivingEntity body, float pt, PoseStack ps, MultiBufferSource buffers, int light) {
        body.setPos(p.getX(), p.getY(), p.getZ());
        body.xo = p.xo;
        body.yo = p.yo;
        body.zo = p.zo;
        body.setYRot(p.getYRot());
        body.setXRot(p.getXRot());
        body.yRotO = p.yRotO;
        body.xRotO = p.xRotO;
        body.yBodyRot = p.yBodyRot;
        body.yBodyRotO = p.yBodyRotO;
        body.yHeadRot = p.yHeadRot;
        body.yHeadRotO = p.yHeadRotO;
        body.attackAnim = p.attackAnim;
        body.oAttackAnim = p.oAttackAnim;
        body.swinging = p.swinging;
        body.swingingArm = p.swingingArm;
        body.hurtTime = p.hurtTime;
        body.deathTime = p.deathTime;
        body.tickCount = p.tickCount;
        body.setOnGround(p.onGround());
        body.setPose(p.getPose());
        body.setShiftKeyDown(p.isShiftKeyDown());
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND}) {
            body.setItemSlot(slot, p.getItemBySlot(slot));
        }
        ps.pushPose();
        float undo = 1F / poseScale(ps);
        ps.scale(undo, undo, undo);
        boolean drawn = true;
        try {
            EntityRenderer<Entity> renderer = (EntityRenderer<Entity>) (EntityRenderer<?>) Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(body);
            renderer.render(body, Mth.lerp(pt, p.yRotO, p.getYRot()), pt, ps, buffers, light);
        } catch (RuntimeException ex) {
            drawn = false; // a creature of another mod that cannot be drawn this way
        }
        ps.popPose();
        return drawn;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            DUMMIES.clear();
            return;
        }
        DUMMIES.entrySet().removeIf(en -> {
            MorphData.Look look = MorphData.get(en.getKey());
            return look == null || !look.equals(en.getValue().look) || en.getValue().level != level;
        });
        // the legs of the stand-in walk with the wearer's
        for (Map.Entry<UUID, Dummy> en : DUMMIES.entrySet()) {
            Player p = level.getPlayerByUUID(en.getKey());
            if (p != null) en.getValue().body.walkAnimation.update(p.walkAnimation.speed(), 1F);
        }
    }

    /** No human arm in first person while in another body. */
    @SubscribeEvent
    public static void onArm(RenderArmEvent e) {
        MorphData.Look look = MorphData.get(e.getPlayer().getUUID());
        if (look != null && (isShape(look.kind()) || look.kind().equals("toga"))) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut e) {
        MorphData.clear();
        DUMMIES.clear();
    }
}
