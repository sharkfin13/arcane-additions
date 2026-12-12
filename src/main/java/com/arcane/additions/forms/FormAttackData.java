package com.arcane.additions.forms;

import net.minecraft.Util;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Client side: when each form player started their last attack motion. The motion is the plain punch of the player
 * (the same swing as without a form), but it does not depend on the vanilla swing (mods such as Epic Fight replace
 * it) and it follows the player's attack speed: the slower the attack speed, the slower the motion. It starts when
 * the player swings, or when the server says the form player hit something.
 */
public final class FormAttackData {
    private static final Map<UUID, Long> START = new ConcurrentHashMap<>();
    private static final Map<UUID, Boolean> SWINGING = new ConcurrentHashMap<>();

    private FormAttackData() {}

    public static void start(UUID id) {
        long now = Util.getMillis();
        Long old = START.get(id);
        if (old != null && now - old < 250) return; // the same swing seen twice (swing and hit)
        START.put(id, now);
    }

    /** Called every frame for a form player: starts the motion when a new swing begins. */
    public static void observe(Player p) {
        boolean swinging = p.swinging;
        Boolean before = SWINGING.put(p.getUUID(), swinging);
        if (swinging && (before == null || !before)) start(p.getUUID());
    }

    /** Kept for the model code: there is only one kind of attack now. */
    public static int combo(Player p) {
        return 0;
    }

    /** 0 when there is no attack motion, otherwise how far it has come (0..1). baseTicks is its length at 4.0 attack speed. */
    public static float progress(Player p, float baseTicks) {
        Long s = START.get(p.getUUID());
        if (s == null) return 0F;
        double speed = p.getAttributeValue(Attributes.ATTACK_SPEED);
        float ratio = Mth.clamp((float) (4.0 / Math.max(0.5, speed)), 0.6F, 3.0F);
        double durationMs = baseTicks * ratio * 50.0;
        float t = (float) ((Util.getMillis() - s) / durationMs);
        return t >= 1F ? 0F : Math.max(0.001F, t);
    }

    public static void clear() {
        START.clear();
        SWINGING.clear();
    }
}
