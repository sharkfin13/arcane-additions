package com.arcane.additions.forms;

import net.minecraft.Util;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Client side: when each form player started their last attack motion. The motion does not depend on the vanilla swing
 * (mods such as Epic Fight replace it) and it follows the player's attack speed: the slower the attack speed, the slower
 * the motion. It starts when the player swings, or when the server says the form player hit something.
 * Attacks that follow each other quickly count up a combo (0, 1, 2, then 0 again); the model uses it in Epic Fight's
 * battle mode, where each form has three attack motions of its own.
 */
public final class FormAttackData {
    private static final Map<UUID, Long> START = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> COMBO = new ConcurrentHashMap<>();
    private static final Map<UUID, Boolean> SWINGING = new ConcurrentHashMap<>();

    private FormAttackData() {}

    public static void start(UUID id) {
        long now = Util.getMillis();
        Long old = START.get(id);
        if (old != null && now - old < 250) return; // the same swing seen twice (swing and hit)
        int c = 0;
        if (old != null && now - old < 1400) c = (COMBO.getOrDefault(id, -1) + 1) % 3;
        COMBO.put(id, c);
        START.put(id, now);
    }

    /** Called every frame for a form player: starts the motion when a new swing begins. */
    public static void observe(Player p) {
        boolean swinging = p.swinging;
        Boolean before = SWINGING.put(p.getUUID(), swinging);
        if (swinging && (before == null || !before)) start(p.getUUID());
    }

    /** Which hit of the combo the current motion is (0, 1 or 2). */
    public static int combo(Player p) {
        return COMBO.getOrDefault(p.getUUID(), 0);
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
        COMBO.clear();
        SWINGING.clear();
    }
}
