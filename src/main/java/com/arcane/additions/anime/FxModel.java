package com.arcane.additions.anime;

import com.arcane.additions.mobs.AddonEntities;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.Set;

/** Server side handle of one 3D jutsu shape. */
final class FxModel {
    private static final Set<String> KINDS = Set.of("rasen", "shuriken", "sphere", "orb", "arc", "chakra", "human_rib", "human_skel",
            "human_full", "kurama", "cloak1", "cloak2", "cloak3", "toad", "dragon", "dome", "rock", "blackflame", "arrow", "sharingan",
            "vortex", "kirin", "cloud", "chibaku", "gather", "magatama", "chidori", "itachi", "human_perfect", "wakusei", "vanish",
            "sandwall", "sandarmor", "sandcoffin", "sandburst", "sandshuriken", "sandrain", "shadowline", "shadowhand", "shadowspikes",
            "kaiten", "hakke", "lion", "air", "tiger", "reddragon", "peacock", "bandage", "gate_low", "gate_red", "gate_blue", "gate_death",
            "smoke", "log", "leaves", "ropes", "pulse", "crows", "hearts", "sagemark", "sixpaths", "gudou", "chakraarm", "snakearm", "threads", "soul", "fists", "frogfist", "fireball", "lava", "blackspikes", "earthspears", "earthwall", "swamp", "mound", "hounds", "rashomon", "waterfall", "waterprison", "flood", "shark", "gust", "windpress", "crescent", "veins", "palmhit", "kickarc", "drunk", "meatball", "drill", "bigarms", "bugs", "crater", "seal", "healglow", "toadmouth", "hairneedles", "snake", "coffins", "forest", "flowertree", "woodprison", "absorbdome", "enma", "missile", "asura", "beasts", "claybird", "claybig", "clayman", "suckin", "jashin", "needle", "swirlpaper", "icemirrors", "mist", "cube", "inkbeast", "kamui", "swapmark", "pullin", "joueye", "karma",
            "rasenburst", "groundspiral", "shurikenstorm",
            "windshuriken", "bijuushuriken", "bijuustorm",
            "metalshuriken", "papershuriken", "boomerang", "puppetblades", "weaponrain");
    private int ticks;
    private FxEntity entity;

    static boolean has(String kind) {
        return KINDS.contains(kind);
    }

    static int color(HeroDef.Elem e, String kind) {
        switch (kind) {
            case "rasen", "shuriken", "wakusei", "vanish" -> { return 0x6FD6FF; }
            case "windshuriken", "bijuushuriken", "bijuustorm" -> { return 0xD8F4FF; }
            case "metalshuriken", "puppetblades", "weaponrain" -> { return 0xA8B0BC; }
            case "papershuriken" -> { return 0xF4F2EA; }
            case "boomerang" -> { return 0xB07840; }
            case "chidori", "kirin" -> { return 0x7FC8FF; }
            case "itachi", "magatama" -> { return 0xFF5A1E; }
            case "human_perfect" -> { return 0x8A3CF0; }
            case "cloud" -> { return 0x2B2F3A; }
            case "vortex" -> { return 0xD8FFF0; }
            case "sandwall", "sandarmor", "sandcoffin", "sandburst", "sandshuriken", "sandrain" -> { return 0xD4B06A; }
            case "shadowline", "shadowhand", "shadowspikes" -> { return 0x08060C; }
            case "kaiten", "lion" -> { return 0x8FDcFF; }
            case "hakke" -> { return 0x6FC8FF; }
            case "air", "tiger", "gate_low" -> { return 0xF0F6FF; }
            case "gate_red" -> { return 0xE8604A; }
            case "gate_blue" -> { return 0x3FA8FF; }
            case "gate_death", "reddragon" -> { return 0xE81818; }
            case "peacock" -> { return 0xFF7A18; }
            case "bandage" -> { return 0xEDE6D6; }
            case "gather" -> { return 0x140818; }
            case "chibaku" -> { return 0x6B5A48; }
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
        // Chidori is named for its sound: a thousand birds chirping
        if (kind.equals("chidori") && ticks++ % 2 == 0)
            sl.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.2F, 1.6F + sl.random.nextFloat() * 0.4F);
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
