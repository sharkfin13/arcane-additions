package com.arcane.additions.anime;

import com.arcane.additions.mobs.AddonEntities;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.Set;

/** Server side handle of one 3D jutsu shape. */
final class FxModel {
    private static final Set<String> KINDS = Set.of("rasen", "shuriken", "sphere", "orb", "arc", "chakra", "human_rib", "human_skel",
            "human_full", "kurama", "cloak1", "cloak2", "cloak3", "toad", "dragon", "dome", "rock", "blackflame", "arrow", "sharingan");
    private FxEntity entity;

    static boolean has(String kind) {
        return KINDS.contains(kind);
    }

    static int color(HeroDef.Elem e, String kind) {
        switch (kind) {
            case "rasen", "shuriken" -> { return 0x6FD6FF; }
            case "arc" -> { return 0x9FE4FF; }
            case "human_rib", "human_skel", "human_full" -> { return 0x8A3CF0; }
            case "kurama", "cloak1", "cloak2", "cloak3" -> { return 0xFF8A14; }
            case "blackflame" -> { return 0x0A0510; }
            case "rock" -> { return 0x6B5A48; }
            default -> { }
        }
        return switch (e.name()) {
            case "FIRE" -> 0xFF7A18;
            case "ICE" -> 0xBFEFFF;
            case "ELEC" -> 0x9FE4FF;
            case "WIND" -> 0xD8FFF0;
            case "EARTH" -> 0xB08A55;
            case "WATER" -> 0x2E7BE8;
            case "DARK" -> 0x2A0D3A;
            case "LIGHT" -> 0xFFF6B0;
            case "BLOOD" -> 0xD01828;
            case "POISON" -> 0x8FD83A;
            case "PLANT" -> 0x7A5230;
            default -> 0xE8E8FF;
        };
    }

    /** Places the shape for this tick. host is the entity it sticks to (or null for a free one). */
    void draw(ServerLevel sl, String kind, Vec3 at, double size, Vec3 dir, HeroDef.Elem e, LivingEntity host) {
        if (entity == null || entity.isRemoved()) {
            entity = AddonEntities.FX.get().create(sl);
            if (entity == null) return;
            entity.set(kind, (float) size, color(e, kind), host == null ? -1 : host.getId());
            entity.moveTo(at.x, at.y, at.z, yaw(dir, host), pitch(dir));
            sl.addFreshEntity(entity);
        } else {
            entity.moveTo(at.x, at.y, at.z, yaw(dir, host), pitch(dir));
        }
        entity.touch();
    }

    private static float yaw(Vec3 d, LivingEntity host) {
        if (host != null) return host.getYRot();
        return (float) Math.toDegrees(Math.atan2(-d.x, d.z));
    }

    private static float pitch(Vec3 d) {
        return (float) Math.toDegrees(-Math.asin(Math.max(-1, Math.min(1, d.normalize().y))));
    }
}
