package com.arcane.additions.forms;

import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/** Server-side state of the transformations (Golem Form / Witch Form). The state lives in the player's persistent data. */
public final class FormState {
    public static final String KEY = "aa_form";
    public static final String END = "aa_form_end";
    public static final int NONE = 0, GOLEM = 1, WITCH = 2;

    // tuning
    public static final float GOLEM_MAGIC_TAKEN = 0.50F;     // spell / magic damage taken
    public static final float GOLEM_PHYSICAL_TAKEN = 0.72F;  // physical damage taken
    public static final float WITCH_PHYSICAL_TAKEN = 1.30F;  // physical damage taken

    private record Mod(Supplier<Attribute> attr, UUID id, String name, double amount, Operation op) {}

    private static final List<Mod> GOLEM_MODS = List.of(
            new Mod(() -> Attributes.MOVEMENT_SPEED, UUID.fromString("5c1d0a4e-3b2f-4e11-9a10-0a1b2c3d4e01"), "aa_golem_speed", -0.12, Operation.MULTIPLY_TOTAL),
            new Mod(() -> Attributes.ATTACK_DAMAGE, UUID.fromString("5c1d0a4e-3b2f-4e11-9a10-0a1b2c3d4e02"), "aa_golem_damage", 0.45, Operation.MULTIPLY_TOTAL),
            new Mod(() -> Attributes.ATTACK_SPEED, UUID.fromString("5c1d0a4e-3b2f-4e11-9a10-0a1b2c3d4e03"), "aa_golem_attack_speed", -0.45, Operation.MULTIPLY_TOTAL));

    private static final List<Mod> WITCH_MODS = List.of(
            new Mod(() -> Attributes.MOVEMENT_SPEED, UUID.fromString("5c1d0a4e-3b2f-4e11-9a10-0a1b2c3d4e11"), "aa_witch_speed", -0.08, Operation.MULTIPLY_TOTAL),
            new Mod(() -> Attributes.ATTACK_DAMAGE, UUID.fromString("5c1d0a4e-3b2f-4e11-9a10-0a1b2c3d4e12"), "aa_witch_damage", -0.35, Operation.MULTIPLY_TOTAL),
            new Mod(AttributeRegistry.SPELL_POWER::get, UUID.fromString("5c1d0a4e-3b2f-4e11-9a10-0a1b2c3d4e13"), "aa_witch_spell_power", 0.40, Operation.MULTIPLY_BASE),
            new Mod(() -> Attributes.ATTACK_SPEED, UUID.fromString("5c1d0a4e-3b2f-4e11-9a10-0a1b2c3d4e14"), "aa_witch_attack_speed", 0.60, Operation.MULTIPLY_TOTAL));

    private FormState() {}

    /** The form the player is in right now (0 if none or expired). Only meaningful on the server. */
    public static int current(Player p) {
        CompoundTag t = p.getPersistentData();
        int f = t.getInt(KEY);
        if (f != NONE && p.level().getGameTime() < t.getLong(END)) return f;
        return NONE;
    }

    public static void set(ServerPlayer p, int form, int ticks) {
        CompoundTag t = p.getPersistentData();
        t.putInt(KEY, form);
        t.putLong(END, p.level().getGameTime() + ticks);
        ensure(p, form);
        FormNet.broadcast(p, form);
    }

    public static void clear(ServerPlayer p) {
        CompoundTag t = p.getPersistentData();
        t.remove(KEY);
        t.remove(END);
        ensure(p, NONE);
        FormNet.broadcast(p, NONE);
    }

    /** Makes the attribute modifiers match the form (adds the missing ones, removes the others). Cheap enough to run often. */
    public static void ensure(ServerPlayer p, int form) {
        for (Mod m : GOLEM_MODS) apply(p, m, form == GOLEM);
        for (Mod m : WITCH_MODS) apply(p, m, form == WITCH);
    }

    private static void apply(ServerPlayer p, Mod m, boolean on) {
        try {
            AttributeInstance ai = p.getAttribute(m.attr().get());
            if (ai == null) return;
            AttributeModifier ex = ai.getModifier(m.id());
            if (on && ex == null) ai.addTransientModifier(new AttributeModifier(m.id(), m.name(), m.amount(), m.op()));
            else if (!on && ex != null) ai.removeModifier(m.id());
        } catch (Throwable ignored) {
            // an attribute of another mod that is missing or changed: skip it
        }
    }
}
