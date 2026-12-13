package com.arcane.additions.forms;

import com.arcane.additions.forms.client.FormEf;
import net.minecraft.Util;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Client side: when each form player started their last attack motion. The motion follows the player's attack speed:
 * the slower the attack speed, the slower the motion.
 * Normally it starts when the player swings, or when the server says the form player hit something. In Epic Fight's
 * battle mode neither is reliable (the mod replaces the swing), so there the motion is tied to Epic Fight's own action
 * animation: it starts with it, and it runs exactly as long as that animation does (so the motion and the real attack
 * stay together at any attack speed). Every change of that animation, which is every hit of a combo, starts the next
 * motion.
 * Attacks that follow each other quickly count up a combo (0, 1, 2, then 0 again); the model uses it in the battle
 * mode, where each form has three attack motions of its own.
 */
public final class FormAttackData {
    /** If Epic Fight's animation time cannot be read, the battle-mode motions are this many times longer than normal. */
    private static final float EF_SLOWER = 1.6F;
    /** How long after the last attack the next one still counts as part of the combo. */
    private static final long COMBO_WINDOW_MS = 2000L;

    private static final Map<UUID, Long> START = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> COMBO = new ConcurrentHashMap<>();
    private static final Map<UUID, Boolean> SWINGING = new ConcurrentHashMap<>();
    private static final Map<UUID, Boolean> EF_MODE = new ConcurrentHashMap<>();
    private static final Map<UUID, Boolean> EF_ACTING = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> EF_ANIM = new ConcurrentHashMap<>();
    /** How far Epic Fight's animation has come, per player, as seen in the last frame (absent when unknown). */
    private static final Map<UUID, Float> EF_PROGRESS = new ConcurrentHashMap<>();

    private FormAttackData() {}

    /** Called when the server says the form player hit something. Ignored in the battle mode (Epic Fight starts it there). */
    public static void start(UUID id) {
        if (EF_MODE.getOrDefault(id, false)) return;
        begin(id);
    }

    private static void begin(UUID id) {
        long now = Util.getMillis();
        Long old = START.get(id);
        if (old != null && now - old < 150) return; // the same attack seen twice
        int c = 0;
        if (old != null && now - old < COMBO_WINDOW_MS) c = (COMBO.getOrDefault(id, -1) + 1) % 3;
        COMBO.put(id, c);
        START.put(id, now);
    }

    /** Called every frame for a form player: starts the motion when a new attack begins. */
    public static void observe(Player p) {
        UUID id = p.getUUID();
        boolean ef = FormEf.battle(p) && FormEf.attackReadable();
        EF_MODE.put(id, ef);
        if (ef) {
            boolean acting = FormEf.acting(p);
            int anim = acting ? FormEf.animation(p) : 0;
            Boolean was = EF_ACTING.put(id, acting);
            Integer lastAnim = EF_ANIM.put(id, anim);
            if (acting && (was == null || !was || (lastAnim != null && lastAnim != anim && anim != 0))) begin(id);
            float prog = acting ? FormEf.animationProgress(p) : -1F;
            if (prog >= 0F) EF_PROGRESS.put(id, prog); else EF_PROGRESS.remove(id);
            SWINGING.put(id, p.swinging);
            return;
        }
        EF_ACTING.put(id, false);
        EF_PROGRESS.remove(id);
        boolean swinging = p.swinging;
        Boolean before = SWINGING.put(id, swinging);
        if (swinging && (before == null || !before)) begin(id);
    }

    /** Which hit of the combo the current motion is (0, 1 or 2). */
    public static int combo(Player p) {
        return COMBO.getOrDefault(p.getUUID(), 0);
    }

    /** 0 when there is no attack motion, otherwise how far it has come (0..1). baseTicks is its length at 4.0 attack speed. */
    public static float progress(Player p, float baseTicks) {
        UUID id = p.getUUID();
        if (EF_MODE.getOrDefault(id, false)) {
            Float prog = EF_PROGRESS.get(id);
            if (prog != null) return prog >= 1F ? 0F : Math.max(0.001F, prog); // exactly as long as the Epic Fight animation
            if (!EF_ACTING.getOrDefault(id, false)) return 0F;
        }
        Long s = START.get(id);
        if (s == null) return 0F;
        double speed = p.getAttributeValue(Attributes.ATTACK_SPEED);
        float ratio = Mth.clamp((float) (4.0 / Math.max(0.5, speed)), 0.6F, 3.0F);
        if (EF_MODE.getOrDefault(id, false)) ratio *= EF_SLOWER;
        double durationMs = baseTicks * ratio * 50.0;
        float t = (float) ((Util.getMillis() - s) / durationMs);
        return t >= 1F ? 0F : Math.max(0.001F, t);
    }

    public static void clear() {
        START.clear();
        COMBO.clear();
        SWINGING.clear();
        EF_MODE.clear();
        EF_ACTING.clear();
        EF_ANIM.clear();
        EF_PROGRESS.clear();
    }
}
